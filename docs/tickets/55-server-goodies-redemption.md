# [VIJAY] Add server-backed goodies and redemption

Issue: #55

**Part of #47**

## Summary
Serve the goodies catalogue and process redemptions using server-owned inventory and points so a voucher is issued only when stock and balance checks succeed atomically.

## Backlog ID
E4.9c

## Scope
- Add authenticated callable reads for the goodies catalogue and the signed-in athlete's redemption history.
- Add a callable redemption operation that derives the athlete ID from auth context and atomically checks points and stock, deducts points, decrements inventory, and issues a unique voucher.
- Reject duplicate or invalid redemptions without partial writes.
- Replace client-side redemption and demo inventory access in the shared repository/store without changing screens.
- Add emulator tests for success, insufficient points, sold-out items, duplicate requests, and concurrent inventory changes.

## Acceptance criteria
- [ ] A successful redemption atomically deducts the correct points, decrements one item, and returns a unique voucher.
- [ ] Insufficient balance, no stock, and duplicate requests leave both balance and stock unchanged.
- [ ] Client-supplied user IDs or point balances cannot authorize a redemption.
- [ ] Redemption history is scoped to the authenticated athlete.
- [ ] Shared app screens use the backend implementation without UI changes.
- [ ] Emulator tests verify atomic behavior and failure cases.

## Out of scope
Prediction grading/leaderboards and organizer inventory-management UI.

## Depends on
#54

## Platforms
Both Android and iOS.
