#!/bin/bash

# Colors for output
GREEN='\033[0;32m'
BLUE='\033[0;34m'
RED='\033[0;31m'
NC='\033[0m' # No Color

BASE_URL="http://localhost:8080/api/auth"

echo -e "${BLUE}=== Testing Authentication API ===${NC}\n"

# 1. Register a new user
echo -e "${GREEN}1. Registering new user...${NC}"
REGISTER_RESPONSE=$(curl -s -X POST "$BASE_URL/register" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test User",
    "email": "test@example.com",
    "password": "password123"
  }')

echo "Response: $REGISTER_RESPONSE"
echo ""

# Extract tokens from registration response
ACCESS_TOKEN=$(echo $REGISTER_RESPONSE | grep -o '"accessToken":"[^"]*' | cut -d'"' -f4)
REFRESH_TOKEN=$(echo $REGISTER_RESPONSE | grep -o '"refreshToken":"[^"]*' | cut -d'"' -f4)

if [ -n "$ACCESS_TOKEN" ]; then
    echo -e "${GREEN}✓ Registration successful${NC}"
    echo "Access Token: ${ACCESS_TOKEN:0:50}..."
    echo "Refresh Token: ${REFRESH_TOKEN:0:50}..."
else
    echo -e "${RED}✗ Registration failed${NC}"
fi
echo ""

# 2. Login with the user
echo -e "${GREEN}2. Logging in with credentials...${NC}"
LOGIN_RESPONSE=$(curl -s -X POST "$BASE_URL/login" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "test@example.com",
    "password": "password123"
  }')

echo "Response: $LOGIN_RESPONSE"
echo ""

# Extract tokens from login response
ACCESS_TOKEN=$(echo $LOGIN_RESPONSE | grep -o '"accessToken":"[^"]*' | cut -d'"' -f4)
REFRESH_TOKEN=$(echo $LOGIN_RESPONSE | grep -o '"refreshToken":"[^"]*' | cut -d'"' -f4)

if [ -n "$ACCESS_TOKEN" ]; then
    echo -e "${GREEN}✓ Login successful${NC}"
    echo "Access Token: ${ACCESS_TOKEN:0:50}..."
    echo "Refresh Token: ${REFRESH_TOKEN:0:50}..."
else
    echo -e "${RED}✗ Login failed${NC}"
fi
echo ""

# 3. Test protected endpoint
echo -e "${GREEN}3. Testing protected endpoint with access token...${NC}"
PROTECTED_RESPONSE=$(curl -s -X GET "http://localhost:8080/api/users/me" \
  -H "Authorization: Bearer $ACCESS_TOKEN")

echo "Response: $PROTECTED_RESPONSE"
echo ""

# 4. Refresh the token
echo -e "${GREEN}4. Refreshing access token...${NC}"
REFRESH_RESPONSE=$(curl -s -X POST "$BASE_URL/refresh" \
  -H "Content-Type: application/json" \
  -d "{
    \"refreshToken\": \"$REFRESH_TOKEN\"
  }")

echo "Response: $REFRESH_RESPONSE"
echo ""

NEW_ACCESS_TOKEN=$(echo $REFRESH_RESPONSE | grep -o '"accessToken":"[^"]*' | cut -d'"' -f4)
NEW_REFRESH_TOKEN=$(echo $REFRESH_RESPONSE | grep -o '"refreshToken":"[^"]*' | cut -d'"' -f4)

if [ -n "$NEW_ACCESS_TOKEN" ]; then
    echo -e "${GREEN}✓ Token refresh successful${NC}"
    echo "New Access Token: ${NEW_ACCESS_TOKEN:0:50}..."
    echo "New Refresh Token: ${NEW_REFRESH_TOKEN:0:50}..."
else
    echo -e "${RED}✗ Token refresh failed${NC}"
fi
echo ""

# 5. Logout
echo -e "${GREEN}5. Logging out...${NC}"
LOGOUT_RESPONSE=$(curl -s -X POST "$BASE_URL/logout" \
  -H "Content-Type: application/json" \
  -d "{
    \"refreshToken\": \"$NEW_REFRESH_TOKEN\"
  }")

echo "Response: $LOGOUT_RESPONSE"
echo ""

# 6. Try to use revoked refresh token
echo -e "${GREEN}6. Attempting to use revoked refresh token (should fail)...${NC}"
REVOKED_RESPONSE=$(curl -s -X POST "$BASE_URL/refresh" \
  -H "Content-Type: application/json" \
  -d "{
    \"refreshToken\": \"$NEW_REFRESH_TOKEN\"
  }")

echo "Response: $REVOKED_RESPONSE"
echo ""

if echo "$REVOKED_RESPONSE" | grep -q "error"; then
    echo -e "${GREEN}✓ Token revocation working correctly${NC}"
else
    echo -e "${RED}✗ Token should have been revoked${NC}"
fi

echo -e "\n${BLUE}=== Testing Complete ===${NC}"
