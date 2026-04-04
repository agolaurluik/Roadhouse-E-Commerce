# Roadhouse Strings Detailed ERD

This document provides a more detailed Entity Relationship Diagram than the simplified README version.

It includes:
- entities and key attributes
- primary keys and foreign keys
- cardinality and modality
- notable constraints and implementation notes

## Cardinality and Modality Legend

- `||` = exactly one (mandatory)
- `o|` = zero or one (optional)
- `|{` = one or many (mandatory many)
- `o{` = zero or many (optional many)

## Overview ERD (Small)

```mermaid
erDiagram
    USER ||--o{ CART : owns
    USER o|--o{ ORDER : places
    USER ||--o{ PRODUCT_REVIEW : writes

    BRAND ||--o{ PRODUCT : brands
    CATEGORY ||--o{ PRODUCT : categorizes

    CART ||--o{ CART_ITEM : contains
    PRODUCT ||--o{ CART_ITEM : added_as

    ORDER ||--|{ ORDER_ITEM : contains
    PRODUCT ||--o{ ORDER_ITEM : purchased_as
    ORDER ||--o| PAYMENT : paid_by
    ORDER ||--o{ REFUND : has
    ORDER o|--o{ ORDER_STOCK_RESERVATION : reserves

    PRODUCT ||--o{ PRODUCT_REVIEW : receives
    PRODUCT_REVIEW ||--o{ REVIEW_HELPFULNESS : has_votes
```

## Focused ERD 1: Identity and Access

```mermaid
erDiagram
    USER {
        bigint id PK
        string email
        string email_lookup_hash UK
        string password_hash
        boolean two_factor_enabled
        timestamp created_at
    }

    OAUTH_ACCOUNT {
        bigint id PK
        bigint user_id FK
        string provider
        string provider_user_id
    }

    REFRESH_TOKEN {
        bigint id PK
        bigint user_id FK
        string refresh_token_hash
        timestamp expiry_date
        boolean revoked
    }

    PASSWORD_RESET_TOKEN {
        bigint id PK
        string token UK
        bigint user_id FK
        timestamp expiry_date
    }

    USER ||--o{ OAUTH_ACCOUNT : has_linked_accounts
    USER ||--o{ REFRESH_TOKEN : has_refresh_tokens
    USER ||--o{ PASSWORD_RESET_TOKEN : has_reset_tokens
```

## Focused ERD 2: Product Catalog

```mermaid
erDiagram
    BRAND {
        bigint id PK
        string name
        boolean active
    }

    CATEGORY {
        bigint id PK
        string name
        boolean active
        bigint recommended_category_id FK
    }

    PRODUCT {
        bigint id PK
        string name
        decimal price
        int stock_quantity
        bigint brand_id FK
        bigint category_id FK
        decimal sale_price
        json specs
        double average_rating
        int rating_count
    }

    BRAND ||--o{ PRODUCT : brands
    CATEGORY ||--o{ PRODUCT : categorizes
    CATEGORY o|--o{ CATEGORY : recommends
```

## Focused ERD 3: Cart and Guest Checkout Prep

```mermaid
erDiagram
    USER {
        bigint id PK
        string email
    }

    CART {
        bigint id PK
        bigint user_id FK
        string guest_token UK
        string guest_token_hash UK
        string status
        timestamp expires_at
    }

    CART_ITEM {
        bigint id PK
        bigint cart_id FK
        bigint product_id FK
        int quantity
        decimal unit_price
    }

    PRODUCT {
        bigint id PK
        string name
        decimal price
    }

    USER o|--o{ CART : owns
    CART ||--o{ CART_ITEM : contains
    PRODUCT ||--o{ CART_ITEM : appears_in
```

## Focused ERD 4: Orders, Payment, and Fulfillment

```mermaid
erDiagram
    USER {
        bigint id PK
        string email
    }

    ORDER {
        bigint id PK
        string order_number UK
        bigint user_id FK
        string status
        decimal subtotal
        decimal shipping_cost
        decimal total
        string currency
        string shipping_option_name
        string shipping_eta
    }

    ORDER_ITEM {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        string product_name
        int quantity
        decimal unit_price
    }

    PAYMENT {
        bigint id PK
        bigint order_id FK
        string provider
        string status
        decimal amount
        string payment_intent_id UK
    }

    REFUND {
        bigint id PK
        bigint order_id FK
        decimal amount
        string status
        string reason
    }

    DELIVERY_OPTION {
        bigint id PK
        string code UK
        string name
        string eta
        decimal price
        boolean active
    }

    ORDER_STOCK_RESERVATION {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        int quantity
        string status
        timestamp expires_at
    }

    PRODUCT {
        bigint id PK
        string name
    }

    USER o|--o{ ORDER : places
    ORDER ||--|{ ORDER_ITEM : contains
    PRODUCT ||--o{ ORDER_ITEM : purchased_as
    ORDER ||--o| PAYMENT : paid_by
    ORDER ||--o{ REFUND : has
    ORDER o|--o{ ORDER_STOCK_RESERVATION : reserves
    PRODUCT ||--o{ ORDER_STOCK_RESERVATION : reserved_product
```

## Focused ERD 5: Reviews and Customer Support

```mermaid
erDiagram
    USER {
        bigint id PK
        string email
    }

    PRODUCT {
        bigint id PK
        string name
    }

    PRODUCT_REVIEW {
        bigint id PK
        bigint product_id FK
        bigint user_id FK
        int rating
        string comment
        timestamp created_at
    }

    REVIEW_HELPFULNESS {
        bigint id PK
        bigint review_id FK
        bigint user_id FK
        boolean is_helpful
        timestamp created_at
    }

    CONTACT_MESSAGE {
        bigint id PK
        string first_name
        string last_name
        string email
        string query_type
        boolean is_read
        boolean is_resolved
        bigint user_id_ref
        timestamp submitted_at
    }

    USER ||--o{ PRODUCT_REVIEW : writes
    PRODUCT ||--o{ PRODUCT_REVIEW : receives
    PRODUCT_REVIEW ||--o{ REVIEW_HELPFULNESS : has_votes
    USER ||--o{ REVIEW_HELPFULNESS : casts_votes
    USER o|--o{ CONTACT_MESSAGE : submits
```

## Constraint Notes

- `cart_items` has a unique key on `(cart_id, product_id)`.
- `product_reviews` has a unique key on `(product_id, user_id)`.
- `review_helpfulness` has a unique key on `(review_id, user_id)`.
- `oauth_accounts` has a unique key on `(provider, provider_user_id)`.
- `orders.order_number`, `payments.payment_intent_id`, and several token/lookup fields are unique.

## Modeling Notes

- `ORDER` embeds `OrderAddress` fields directly (shown as `ship_*` attributes above).
- `CONTACT_MESSAGE.userId` is stored as a scalar reference, not a JPA foreign key relation.
- `ORDER.shippingOptionName` and `ORDER.shippingEta` are denormalized text snapshots, so `DELIVERY_OPTION` is currently not linked by FK.
- `USER.roles` and `USER.backupCodes` are element collections stored in separate collection tables generated by JPA.
