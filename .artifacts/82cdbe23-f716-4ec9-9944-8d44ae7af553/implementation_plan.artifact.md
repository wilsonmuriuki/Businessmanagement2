# Revised Implementation Plan - Ruvo Retail App Bug Fixes & Sync Robustness

This plan addresses sync queue failures (`CREATE_PRODUCT`), queue ordering, sale idempotency, timestamp consistency, pull cursor reliability, dashboard duplicate entries, pagination, JPA ID handling, and Jackson object mapping.

## User Review Required

> [!IMPORTANT]
> - All changes are strictly read-only until you approve this plan.
> - The 5 queued sync items will be preserved and correctly reprocessed once `CREATE_PRODUCT` is supported on the backend and queue ordering is applied.
> - No local database clearing or sale deletion commands will be executed (`DatabaseModule` uses safe Room migrations 7->8 and 8->9 without destructive fallback).
> - Deployment Order: Backward-compatible backend changes must be deployed first, followed by client app updates. SQL migrations must be run on Railway before deploying code since `ddl-auto` is set to `validate`.

## Detailed Plan Addressing Feedback Points 1-8

1. **Strict UTC Timestamps**: Ensure every place generating an ISO timestamp writes real UTC (ending in `"Z"` via `Instant.now()` or UTC `SimpleDateFormat`), and all UI formatting/display parses and converts to `Africa/Nairobi` (EAT). Include test verifying correct behavior on a device set to `Africa/Nairobi`.
2. **Dashboard Duplicate Prevention**: Do not re-add queued `CREATE_SALE` operations in `DashboardRepository`, since offline sales are already persisted locally in Room when enqueued.
3. **Protect Pending Stock in `performPull`**: In addition to `fetchAndSyncProducts`, ensure `SyncManager.performPull` protects local stock levels for products with pending/unsynced operations so server pull syncs don't overwrite local un-synced stock adjustments.
4. **Pull Pagination**: Ensure pull sync correctly handles pagination when results exceed 100 records per batch (for products, sales, and stock movements), using server cursors/offset/hasNext pages without skipping records.
5. **JPA Product ID Handling**: Explain how JPA accepts a supplied ID despite `@GeneratedValue(strategy = GenerationType.UUID)` (Spring Data JPA / Hibernate checks if ID is null; if a client UUID is supplied, it treats the entity as detached/new with pre-assigned ID; otherwise generates one). Keep it optional for backward compatibility with existing installed apps.
6. **Jackson `ObjectMapper` Configuration in SyncService**: Configure `ObjectMapper` in `SyncService` to support Java Time (`JavaTimeModule`) for `Instant` fields and allow unknown/extra payload fields (`FAIL_ON_UNKNOWN_PROPERTIES = false`).
7. **Database SQL Migrations (`ddl-auto: validate`)**: List required SQL migration scripts (e.g., handling any new columns with defaults/updates for existing rows) and specify that they must be executed on Railway prior to deploying code.
8. **Automated Tests (Items 1-4)**: Add specific unit tests for:
   - UTC timestamp generation and `Africa/Nairobi` display formatting (with timezone set to Nairobi).
   - Dashboard loading without duplicate queued sales.
   - Stock protection during `performPull`.
   - Pull sync pagination batching.

## Proposed Code Changes

### Backend (Spring Boot)
- **`SyncService.java`**: Configure `ObjectMapper` with `JavaTimeModule` and ignore unknown properties. Handle `CREATE_PRODUCT` with client-supplied UUID product ID. Use server-received time for pull cursor.
- **`Product.java`**: Allow client-supplied UUID ID.
- **`SalesController.java` / `PosCheckoutService.java`**: Respect client-supplied sale ID, receipt number, `soldAt`, and `clientOperationId`.

### Android App (Kotlin / Compose)
- **`SyncDao.kt`**: Order queue by `createdAt ASC`.
- **`DashboardRepository.kt`**: Remove re-adding queued `CREATE_SALE` operations (already in Room).
- **`SyncManager.kt`**: Protect pending stock in `performPull`, handle pagination correctly, use server cursor.
- **`ProductRepository.kt`**: Protect stock during `fetchAndSyncProducts`.
- **`TimeFormatting.kt` & Tests**: Strict UTC generation and Nairobi timezone test cases.
