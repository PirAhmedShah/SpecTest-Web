import json
import re
import time
import uuid

import pytest
from selenium.common.exceptions import StaleElementReferenceException
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import Select, WebDriverWait

from conftest import (
    BASE_URL,
    create_sample_maven_zip,
    create_zip_slip_archive,
    fetch_with_session,
    login,
    logout,
    wait_for,
)

# Shared state across ordered end-to-end flow
STATE = {
    "email": f"e2e_{uuid.uuid4().hex[:8]}@spectest.local",
    "display_name": "E2E Tester",
    "password": "E2eStrongPassword123!",
    "workspace_id": None,
    "requirement_id": None,
    "run_id": None,
}


def test_01_unauthenticated_redirect_and_login_page(driver):
    driver.delete_all_cookies()
    driver.get(f"{BASE_URL}/dashboard")
    assert "/login" in driver.current_url
    assert "Sign In to SpecTest Web" in driver.page_source


def test_02_register_new_user_and_sign_in(driver):
    driver.get(f"{BASE_URL}/register")
    wait_for(driver, By.ID, "email").send_keys(STATE["email"])
    driver.find_element(By.ID, "displayName").send_keys(STATE["display_name"])
    driver.find_element(By.ID, "password").send_keys(STATE["password"])
    driver.find_element(By.CSS_SELECTOR, "button[type='submit']").click()

    WebDriverWait(driver, 10).until(lambda d: "/login" in d.current_url)
    assert "Account created" in driver.page_source

    login(driver, STATE["email"], STATE["password"])
    assert "/dashboard" in driver.current_url
    assert "Accessible Workspaces" in driver.page_source
    assert "Shared Demo Calculator Project" in driver.page_source


def test_03_shared_demo_readonly_for_regular_user(driver):
    demo_link = driver.find_element(By.LINK_TEXT, "Shared Demo Calculator Project")
    demo_link.click()
    WebDriverWait(driver, 10).until(lambda d: "/workspaces/" in d.current_url)
    assert "Shared Demo Calculator Project" in driver.page_source
    # Non-owner must not see Delete or Add Requirement controls on Shared Demo
    assert len(driver.find_elements(By.ID, "reqTitle")) == 0
    assert len(driver.find_elements(By.CSS_SELECTOR, "form[action$='/delete']")) == 0


def test_04_upload_zip_slip_archive_blocked(driver, tmp_path):
    evil_zip = create_zip_slip_archive(tmp_path / "evil.zip")
    driver.get(f"{BASE_URL}/dashboard")
    wait_for(driver, By.ID, "wsName").send_keys("Malicious ZipSlip Attempt")
    driver.find_element(By.ID, "wsFile").send_keys(str(evil_zip))
    driver.find_element(By.CSS_SELECTOR, "form[action='/workspaces'] button[type='submit']").click()

    WebDriverWait(driver, 10).until(lambda d: "Zip-Slip" in d.page_source or "alert-danger" in d.page_source)
    assert "Zip-Slip" in driver.page_source or "Blocked" in driver.page_source
    assert "java.lang." not in driver.page_source  # No raw stack trace


def test_05_upload_valid_maven_zip_and_ast_inventory(driver, tmp_path):
    sample_zip = create_sample_maven_zip(tmp_path / "e2e-calculator.zip")
    driver.get(f"{BASE_URL}/dashboard")
    wait_for(driver, By.ID, "wsName").send_keys("E2E Calculator Workspace")
    driver.find_element(By.ID, "wsFile").send_keys(str(sample_zip))
    driver.find_element(By.CSS_SELECTOR, "form[action='/workspaces'] button[type='submit']").click()

    WebDriverWait(driver, 15).until(lambda d: re.search(r"/workspaces/\d+$", d.current_url))
    STATE["workspace_id"] = int(driver.current_url.rstrip("/").split("/")[-1])

    page = driver.page_source
    assert "E2E Calculator Workspace" in page
    assert "PARSED" in page
    assert "com.demo.Calculator" in page
    assert "calculateDiscount(int, int)" in page
    assert "formatLabel(String)" in page


def test_06_requirement_crud_lifecycle(driver):
    ws_id = STATE["workspace_id"]
    driver.get(f"{BASE_URL}/workspaces/{ws_id}")
    wait_for(driver, By.ID, "reqTitle").send_keys("Discount stays within non-negative bounds")
    driver.find_element(By.ID, "reqStmt").send_keys(
        "calculateDiscount(int price, int percent) returns a value in [0, 1000] for valid inputs."
    )
    driver.find_element(By.ID, "reqClass").send_keys("com.demo.Calculator")
    driver.find_element(By.ID, "reqMethod").send_keys("calculateDiscount(int, int)")
    driver.find_element(By.CSS_SELECTOR, f"form[action='/workspaces/{ws_id}/requirements'] button[type='submit']").click()

    WebDriverWait(driver, 10).until(
        lambda d: re.search(r"/requirements/\d+$", d.current_url) or "REQ-001" in d.page_source
    )
    if not re.search(r"/requirements/\d+$", driver.current_url):
        driver.find_element(By.LINK_TEXT, "Manage").click()
        WebDriverWait(driver, 10).until(lambda d: re.search(r"/requirements/\d+$", d.current_url))
    STATE["requirement_id"] = int(driver.current_url.rstrip("/").split("/")[-1])
    assert "REQ-001" in driver.page_source
    assert "Discount stays within non-negative bounds" in driver.page_source

    # Edit requirement title
    edit_form = driver.find_element(By.CSS_SELECTOR, f"form[action='/requirements/{STATE['requirement_id']}/edit']")
    title_input = edit_form.find_element(By.NAME, "title")
    title_input.clear()
    title_input.send_keys("Discount stays within [0, 1000] (Updated)")
    edit_form.find_element(By.CSS_SELECTOR, "button[type='submit']").click()

    WebDriverWait(driver, 10).until(lambda d: "Discount stays within [0, 1000] (Updated)" in d.page_source)


def test_07_llm_consent_preview_and_manual_fallback(driver):
    req_id = STATE["requirement_id"]
    driver.get(f"{BASE_URL}/requirements/{req_id}")
    preview_text = wait_for(driver, By.CSS_SELECTOR, "pre.code-block").text
    assert "REQ-001" in preview_text
    assert "calculateDiscount(int, int)" in preview_text
    assert "SPECTEST_LLM_API_KEY" not in driver.page_source

    # Submit WITH consent when LLM is unconfigured -> graceful manual fallback (no crash)
    chk = driver.find_element(By.ID, "consentCheck")
    driver.execute_script("arguments[0].click();", chk)
    btn = driver.find_element(By.CSS_SELECTOR, f"form[action='/requirements/{req_id}/invariants/llm-propose'] button[type='submit']")
    driver.execute_script("arguments[0].click();", btn)
    WebDriverWait(driver, 10).until(lambda d: "manual" in d.page_source.lower() or "alert" in d.page_source)
    assert "java.lang." not in driver.page_source


def test_08_manual_invariant_creation_and_human_review(driver):
    req_id = STATE["requirement_id"]
    driver.get(f"{BASE_URL}/requirements/{req_id}")

    # Create #1: NUMERIC_RANGE -> will APPROVE
    Select(wait_for(driver, By.ID, "propType")).select_by_value("NUMERIC_RANGE")
    cfg = driver.find_element(By.ID, "cfgJson")
    cfg.clear()
    cfg.send_keys('{"min": 0, "max": 1000}')
    driver.find_element(By.ID, "ratText").send_keys("Discounted price cannot be negative or exceed 1000.")
    driver.find_element(By.CSS_SELECTOR, f"form[action='/requirements/{req_id}/invariants/manual'] button[type='submit']").click()
    WebDriverWait(driver, 10).until(lambda d: "DRAFT" in d.page_source)

    # Approve it
    approve_btn = driver.find_element(By.XPATH, "//button[normalize-space()='Approve']")
    driver.execute_script("arguments[0].click();", approve_btn)
    WebDriverWait(driver, 10).until(lambda d: "APPROVED" in d.page_source)

    # Reload cleanly before creating #2: EXCEPTION_ON_INVALID_INPUT -> will REJECT
    driver.get(f"{BASE_URL}/requirements/{req_id}")
    Select(wait_for(driver, By.ID, "propType")).select_by_value("EXCEPTION_ON_INVALID_INPUT")
    cfg = driver.find_element(By.ID, "cfgJson")
    cfg.clear()
    cfg.send_keys('{"exceptionClass": "IllegalArgumentException", "invalidMode": "NEGATIVE", "targetParamIndex": 0}')
    driver.find_element(By.ID, "ratText").send_keys("Reject test invariant for review workflow check.")
    add_btn = driver.find_element(By.CSS_SELECTOR, f"form[action='/requirements/{req_id}/invariants/manual'] button[type='submit']")
    driver.execute_script("arguments[0].click();", add_btn)
    WebDriverWait(driver, 10).until(lambda d: "Reject test invariant" in d.page_source)

    # Reject the newly added DRAFT invariant
    reject_btns = driver.find_elements(By.XPATH, "//button[normalize-space()='Reject']")
    driver.execute_script("arguments[0].click();", reject_btns[0])
    WebDriverWait(driver, 10).until(lambda d: "REJECTED" in d.page_source)


def test_09_trigger_sandbox_run_and_export_html_csv_json(driver):
    ws_id = STATE["workspace_id"]
    driver.get(f"{BASE_URL}/workspaces/{ws_id}/runs")
    Select(wait_for(driver, By.ID, "runType")).select_by_value("GENERATED")
    sc = driver.find_element(By.ID, "sampleCount")
    sc.clear()
    sc.send_keys("50")
    driver.find_element(By.CSS_SELECTOR, f"form[action='/workspaces/{ws_id}/runs'] button[type='submit']").click()

    WebDriverWait(driver, 15).until(lambda d: re.search(r"/runs/\d+$", d.current_url))
    STATE["run_id"] = int(driver.current_url.rstrip("/").split("/")[-1])

    # Wait briefly for async execution state transition (QUEUED/RUNNING/COMPLETED/FAILED)
    time.sleep(2)
    driver.refresh()
    assert f"Run #{STATE['run_id']}" in driver.page_source
    assert "Download HTML Report" in driver.page_source
    assert "Download CSV" in driver.page_source
    assert "Download JSON" in driver.page_source

    # Verify HTML report endpoint
    status, ctype, body = fetch_with_session(driver, f"/runs/{STATE['run_id']}/report.html")
    assert status == 200
    assert "text/html" in ctype
    assert "E2E Calculator Workspace" in body

    # Verify CR-001 CSV export endpoint
    status, ctype, body = fetch_with_session(driver, f"/runs/{STATE['run_id']}/report.csv")
    assert status == 200
    assert "text/csv" in ctype
    assert "run_id,workspace_name,source_hash,run_type,sample_count,test_name" in body

    # Verify CR-001 JSON export endpoint
    status, ctype, body = fetch_with_session(driver, f"/runs/{STATE['run_id']}/report.json")
    assert status == 200
    assert "application/json" in ctype
    payload = json.loads(body)
    assert payload["runId"] == STATE["run_id"]
    assert payload["workspaceName"] == "E2E Calculator Workspace"


def test_10_regular_user_blocked_from_admin_panel(driver):
    status, _, _ = fetch_with_session(driver, "/admin")
    assert status == 403


def test_11_admin_panel_backup_and_user_toggle(driver):
    logout(driver)
    login(driver, "admin@spectest.local", "AdminPass123!")
    assert "/dashboard" in driver.current_url

    driver.get(f"{BASE_URL}/admin")
    assert "Administration &amp; Operations" in driver.page_source or "Administration & Operations" in driver.page_source
    assert "LLM Configuration Status" in driver.page_source
    assert "Not Configured (Manual Mode)" in driver.page_source

    # Trigger backup readiness verification
    driver.find_element(By.CSS_SELECTOR, "form[action='/admin/backup'] button[type='submit']").click()
    WebDriverWait(driver, 10).until(lambda d: "Backup" in d.page_source)

    # Toggle our E2E test user Disable -> Activate
    row = driver.find_element(By.XPATH, f"//tr[td[normalize-space()='{STATE['email']}']]")
    assert "Active" in row.text
    btn = row.find_element(By.CSS_SELECTOR, "button[type='submit']")
    driver.execute_script("arguments[0].click();", btn)
    WebDriverWait(driver, 10, ignored_exceptions=(StaleElementReferenceException,)).until(
        lambda d: "Disabled" in d.find_element(By.XPATH, f"//tr[td[normalize-space()='{STATE['email']}']]").text
    )

    row = driver.find_element(By.XPATH, f"//tr[td[normalize-space()='{STATE['email']}']]")
    btn = row.find_element(By.CSS_SELECTOR, "button[type='submit']")
    driver.execute_script("arguments[0].click();", btn)
    WebDriverWait(driver, 10, ignored_exceptions=(StaleElementReferenceException,)).until(
        lambda d: "Active" in d.find_element(By.XPATH, f"//tr[td[normalize-space()='{STATE['email']}']]").text
    )

    # Confirm admin cannot disable themselves
    admin_row = driver.find_element(By.XPATH, "//tr[td[normalize-space()='admin@spectest.local']]")
    assert admin_row.find_element(By.CSS_SELECTOR, "button[type='submit']").get_attribute("disabled") is not None


def test_12_cleanup_and_sign_out(driver):
    # Delete the E2E workspace via admin so the live DB stays tidy
    ws_id = STATE["workspace_id"]
    driver.get(f"{BASE_URL}/workspaces/{ws_id}")
    driver.find_element(By.CSS_SELECTOR, f"form[action='/workspaces/{ws_id}/delete'] button[type='submit']").click()
    WebDriverWait(driver, 10).until(lambda d: "/dashboard" in d.current_url)

    logout(driver)
    assert "/login" in driver.current_url
