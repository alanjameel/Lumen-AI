# Security Specification — Lumen Chat

## 1. Data Invariants
1. **Strict Private Ownership**: Every chat thread (`/users/{userId}/chats/{chatId}`), message (`/users/{userId}/chats/{chatId}/messages/{messageId}`), and settings document (`/users/{userId}/settings/preferences`) belongs exclusively to `userId` where `request.auth.uid == userId` and `request.auth.token.email_verified == true`.
2. **Parent Existence (Master Gate)**: A `ChatMessage` can only be created when its parent `ChatThread` at `/users/{userId}/chats/{chatId}` exists and is owned by `request.auth.uid`, and `incoming().chatId == chatId`.
3. **Immutable Fields**: `ownerId`, `createdAt`, `chatId`, and `role` cannot be changed after creation.
4. **Temporal Integrity**: `createdAt` on create and `updatedAt` on create/update must equal `request.time`.
5. **Bounded Sizes & Zero Shadow Fields**: All strings enforce explicit `.size()` caps matching `firebase-blueprint.json`; `attachments` is strictly bounded to `<= 6` items; `hasAll`/`hasOnly` on create and `affectedKeys().hasOnly(...)` on update reject all ghost fields.

## 2. The "Dirty Dozen" Adversarial Payloads
1. **Unauthenticated Read**: Read `/users/uidA/chats/c1` with `auth == null` -> `PERMISSION_DENIED`.
2. **Cross-User Thread Read**: User `uidB` attempts `get` or `list` on `/users/uidA/chats` -> `PERMISSION_DENIED`.
3. **Unverified Email Write**: Authenticated user with `email_verified: false` creates a chat -> `PERMISSION_DENIED`.
4. **Identity Spoofing on Create**: User `uidA` creates `/users/uidA/chats/c1` with `{ ownerId: "uidB", ... }` -> `PERMISSION_DENIED`.
5. **Shadow / Ghost Field Injection**: Create chat with extra field `{ isAdmin: true }` -> `PERMISSION_DENIED`.
6. **ID Poisoning**: Create chat with path ID containing invalid characters or length > 128 -> `PERMISSION_DENIED`.
7. **Orphaned Message Write**: Create message under nonexistent parent `/users/uidA/chats/missing/messages/m1` -> `PERMISSION_DENIED`.
8. **Chat ID Mismatch**: Create message under `chats/c1` with payload `chatId: "c2"` -> `PERMISSION_DENIED`.
9. **Client Timestamp Forgery**: Create chat with `createdAt` set to a past timestamp instead of `request.time` -> `PERMISSION_DENIED`.
10. **Immutable Field Mutation**: Update chat attempting to alter `ownerId` or `createdAt` -> `PERMISSION_DENIED`.
11. **Value Poisoning on Settings**: Update `settings/preferences` with `speechRate: 99` or `systemInstruction` > 4000 chars -> `PERMISSION_DENIED`.
12. **Unbounded Array Abuse**: Create message with 7 attachment items (`attachments.size() > 6`) -> `PERMISSION_DENIED`.
