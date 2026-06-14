# ANTHONPOS — Restaurant POS System

A JavaFX-based Point-of-Sale system with inventory deduction, order management, reservations, and sales reporting. Uses **Supabase (PostgreSQL)** as the backend database.

## Tech Stack
- Java 21
- JavaFX 21
- Maven
- Supabase (PostgreSQL via JDBC)

## Setup

### 1. Clone the repository
```bash
git clone https://github.com/YOUR_USERNAME/YOUR_REPO_NAME.git
```

### 2. Configure the database
Copy the example config and fill in your Supabase credentials:
```bash
cp db.properties.example db.properties
```
Then edit `db.properties` with your actual Supabase URL, user, and password.

Update `DatabaseConnection.java` to read from `db.properties` instead of hardcoded values.

### 3. Build and run
```bash
mvn clean javafx:run
```

## Modules
- **Home** — Dashboard overview
- **Order** — Place and manage orders
- **Inventory** — Track ingredient stock with auto-deduction on orders
- **AddFood** — Menu item and ingredient management
- **MenuManagement** — Category management
- **Reservation** — Table reservations
- **SalesReport** — Sales analytics


## UPDATES
- Inventory connection now works with auto deduction and creation of ingredients.
- Added Packaging Table on Inventory Menu (Still lacking connection to Menu Creation and Recipe Addition)
- Merged Inventory and Reservation Updates
- Added features to management and added cookware section on inventory.
- Added Categories to Inventory for better management.
  
