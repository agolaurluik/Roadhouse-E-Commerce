#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JMETER_DIR="${SCRIPT_DIR}/.."
JMETER_VERSION="${JMETER_VERSION:-5.6.3}"
JMETER_HOME="${JMETER_DIR}/jmeter-${JMETER_VERSION}"
INSTALL_DIR="${JMETER_HOME}"

echo "JMeter Setup"
echo "============"
echo "Version: ${JMETER_VERSION}"
echo "Install path: ${INSTALL_DIR}"

# Check if already installed
if [[ -d "${INSTALL_DIR}/bin" ]] && [[ -f "${INSTALL_DIR}/bin/jmeter" ]]; then
  echo "✓ JMeter ${JMETER_VERSION} already installed."
  exit 0
fi

# Check prerequisites
echo ""
echo "Checking prerequisites..."
if ! command -v java >/dev/null 2>&1; then
  echo "✗ Java is required but not installed."
  echo "  Install with: sudo apt-get install default-jdk"
  exit 1
fi

JAVA_VERSION=$(java -version 2>&1 | head -n 1)
echo "✓ Java found: ${JAVA_VERSION}"

# Download JMeter
echo ""
echo "Downloading JMeter ${JMETER_VERSION}..."
DOWNLOAD_URL="https://archive.apache.org/dist/jmeter/binaries/apache-jmeter-${JMETER_VERSION}.tgz"
TEMP_DIR=$(mktemp -d)
trap "rm -rf '${TEMP_DIR}'" EXIT

if ! curl -fsS -L "${DOWNLOAD_URL}" -o "${TEMP_DIR}/jmeter.tgz"; then
  echo "✗ Failed to download JMeter from ${DOWNLOAD_URL}"
  exit 1
fi

# Extract
echo "Extracting JMeter..."
tar -xzf "${TEMP_DIR}/jmeter.tgz" -C "${JMETER_DIR}"

if [[ ! -d "${INSTALL_DIR}" ]]; then
  # Some versions extract without version suffix
  EXTRACTED=$(find "${JMETER_DIR}" -maxdepth 1 -type d -name "apache-jmeter*" | head -n 1)
  if [[ -n "${EXTRACTED}" ]] && [[ "${EXTRACTED}" != "${INSTALL_DIR}" ]]; then
    mv "${EXTRACTED}" "${INSTALL_DIR}"
  fi
fi

if [[ ! -f "${INSTALL_DIR}/bin/jmeter" ]]; then
  echo "✗ JMeter extraction failed or paths don't match."
  exit 1
fi

chmod +x "${INSTALL_DIR}/bin/jmeter"

echo ""
echo "✓ JMeter ${JMETER_VERSION} installed successfully!"
echo ""
echo "Quick start:"
echo "  Run GUI:   ${INSTALL_DIR}/bin/jmeter"
echo "  Run test:  ${INSTALL_DIR}/bin/jmeter -n -t <test-plan.jmx> -l <results.csv>"
