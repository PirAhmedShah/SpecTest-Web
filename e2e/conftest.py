import io
import os
import ssl
import urllib.request
import zipfile
from pathlib import Path

import pytest
from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

BASE_URL = os.environ.get("SPECTEST_BASE_URL", "https://localhost").rstrip("/")


@pytest.fixture(scope="session")
def driver():
    options = Options()
    options.add_argument("--headless=new")
    options.add_argument("--no-sandbox")
    options.add_argument("--disable-dev-shm-usage")
    options.add_argument("--ignore-certificate-errors")
    options.add_argument("--window-size=1440,900")
    options.accept_insecure_certs = True

    drv = webdriver.Chrome(options=options)
    drv.implicitly_wait(3)
    yield drv
    drv.quit()


def wait_for(driver, by, selector, timeout=10):
    return WebDriverWait(driver, timeout).until(EC.presence_of_element_located((by, selector)))


def login(driver, email: str, password: str):
    driver.get(f"{BASE_URL}/login")
    wait_for(driver, By.ID, "username").clear()
    driver.find_element(By.ID, "username").send_keys(email)
    driver.find_element(By.ID, "password").clear()
    driver.find_element(By.ID, "password").send_keys(password)
    driver.find_element(By.CSS_SELECTOR, "button[type='submit']").click()
    WebDriverWait(driver, 10).until(lambda d: "/dashboard" in d.current_url or "/login?error" in d.current_url)


def logout(driver):
    driver.get(f"{BASE_URL}/dashboard")
    forms = driver.find_elements(By.CSS_SELECTOR, "form[action='/logout'] button[type='submit']")
    if forms:
        forms[0].click()
        WebDriverWait(driver, 10).until(lambda d: "/login" in d.current_url)
    else:
        driver.delete_all_cookies()
        driver.get(f"{BASE_URL}/login")


def fetch_with_session(driver, path: str) -> tuple[int, str, str]:
    """Perform an authenticated GET using Selenium's current JSESSIONID cookies."""
    cookies = "; ".join(f"{c['name']}={c['value']}" for c in driver.get_cookies())
    req = urllib.request.Request(f"{BASE_URL}{path}", headers={"Cookie": cookies})
    ctx = ssl._create_unverified_context()
    try:
        with urllib.request.urlopen(req, context=ctx, timeout=15) as resp:
            return resp.status, resp.headers.get("Content-Type", ""), resp.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as e:
        return e.code, e.headers.get("Content-Type", ""), e.read().decode("utf-8", errors="replace")


def create_sample_maven_zip(dest: Path) -> Path:
    pom_xml = """<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.demo</groupId>
    <artifactId>e2e-calculator</artifactId>
    <version>1.0.0</version>
    <properties>
        <maven.compiler.source>21</maven.compiler.source>
        <maven.compiler.target>21</maven.compiler.target>
    </properties>
</project>
"""
    calc_java = """package com.demo;

public class Calculator {
    public int calculateDiscount(int price, int percent) {
        if (price < 0 || percent < 0 || percent > 100) {
            throw new IllegalArgumentException("Invalid input");
        }
        return price - (price * percent / 100);
    }

    public String formatLabel(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Blank name");
        }
        return "ITEM-" + name.trim();
    }
}
"""
    with zipfile.ZipFile(dest, "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("pom.xml", pom_xml)
        zf.writestr("src/main/java/com/demo/Calculator.java", calc_java)
    return dest


def create_zip_slip_archive(dest: Path) -> Path:
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("../evil.txt", "zip-slip-payload")
    dest.write_bytes(buf.getvalue())
    return dest
