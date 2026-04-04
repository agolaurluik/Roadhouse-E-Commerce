# Postman Request Examples

Assume base URL `http://localhost:8080`. In Postman you can set an environment variable `baseUrl` to that value and use `{{baseUrl}}` in requests.

Headers for all JSON calls: `Content-Type: application/json`.

## Brand
- List: `GET {{baseUrl}}/api/brands`
- Get by id: `GET {{baseUrl}}/api/brands/1`
- Create (Body → raw → JSON):
```json
{
  "name": "Fender",
  "active": true
}
```
- Update (PUT {{baseUrl}}/api/brands/1, Body → raw → JSON):
```json
{
  "name": "Fender USA",
  "active": true
}
```
- Delete: `DELETE {{baseUrl}}/api/brands/1`

## Category
- List: `GET {{baseUrl}}/api/categories`
- Get by id: `GET {{baseUrl}}/api/categories/1`
- Create (Body → raw → JSON):
```json
{
  "name": "Guitars",
  "active": true
}
```
- Update (PUT {{baseUrl}}/api/categories/1):
```json
{
  "name": "Electric Guitars",
  "active": true
}
```
- Delete: `DELETE {{baseUrl}}/api/categories/1`

## Product
- List: `GET {{baseUrl}}/api/products`
- Get by id: `GET {{baseUrl}}/api/products/1`
- Create (Body → raw → JSON):
```json
{
  "name": "Stratocaster",
  "description": "Alder body, maple neck",
  "price": 1299.99,
  "stockQuantity": 5,
  "brand": { "id": 1 },
  "category": { "id": 1 },
  "imageUrl": "https://example.com/strat.jpg",
  "weight": 3.5,
  "dimensions": "100x35x10"
}
```
- Delete: `DELETE {{baseUrl}}/api/products/1`

Notes:
- Use existing `brand.id` and `category.id` in the product create payload.
- If you run the backend on a different host/port, change the `baseUrl` environment value.
