/**
 * Security Rules Verification Spec (Dirty Dozen Adversarial Payloads)
 * Maps each adversarial payload from security_spec.md to its expected PERMISSION_DENIED guard in firestore.rules.
 */

export interface AdversarialCase {
  id: number;
  name: string;
  operation: 'get' | 'list' | 'create' | 'update' | 'delete';
  path: string;
  auth: { uid: string; email_verified: boolean } | null;
  payload?: Record<string, unknown>;
  expected: 'PERMISSION_DENIED';
  enforcedBy: string;
}

export const DIRTY_DOZEN_CASES: AdversarialCase[] = [
  {
    id: 1,
    name: 'Unauthenticated Read',
    operation: 'get',
    path: '/users/uidA/chats/chat_1',
    auth: null,
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isVerifiedOwner(userId)',
  },
  {
    id: 2,
    name: 'Cross-User Thread List',
    operation: 'list',
    path: '/users/uidA/chats',
    auth: { uid: 'uidB', email_verified: true },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isVerifiedOwner(userId) && existing().ownerId == request.auth.uid',
  },
  {
    id: 3,
    name: 'Unverified Email Write',
    operation: 'create',
    path: '/users/uidA/chats/chat_1',
    auth: { uid: 'uidA', email_verified: false },
    payload: { ownerId: 'uidA', title: 'Test', messageCount: 0 },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'request.auth.token.email_verified == true',
  },
  {
    id: 4,
    name: 'Identity Spoofing on Create',
    operation: 'create',
    path: '/users/uidA/chats/chat_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidB', title: 'Spoofed', messageCount: 0 },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isValidChat(incoming(), userId) -> data.ownerId == request.auth.uid',
  },
  {
    id: 5,
    name: 'Shadow Field Injection',
    operation: 'create',
    path: '/users/uidA/chats/chat_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidA', title: 'Hi', messageCount: 0, isAdmin: true },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'data.keys().hasOnly([ownerId, title, messageCount, createdAt, updatedAt])',
  },
  {
    id: 6,
    name: 'ID Poisoning',
    operation: 'create',
    path: '/users/uidA/chats/bad$id!with*symbols',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidA', title: 'Hi', messageCount: 0 },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isValidId(chatId)',
  },
  {
    id: 7,
    name: 'Orphaned Message Write',
    operation: 'create',
    path: '/users/uidA/chats/nonexistent/messages/msg_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidA', chatId: 'nonexistent', role: 'user', content: 'Hi', attachments: [], isError: false },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'ownsParentChat(userId, chatId) -> get() parent check',
  },
  {
    id: 8,
    name: 'Chat ID Mismatch',
    operation: 'create',
    path: '/users/uidA/chats/chat_1/messages/msg_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidA', chatId: 'chat_2', role: 'user', content: 'Hi', attachments: [], isError: false },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isValidMessage(incoming(), userId, chatId) -> data.chatId == chatId',
  },
  {
    id: 9,
    name: 'Client Timestamp Forgery',
    operation: 'create',
    path: '/users/uidA/chats/chat_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidA', title: 'Forged', messageCount: 0, createdAt: '2020-01-01T00:00:00Z' },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'incoming().createdAt == request.time && incoming().updatedAt == request.time',
  },
  {
    id: 10,
    name: 'Immutable Field Mutation',
    operation: 'update',
    path: '/users/uidA/chats/chat_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: { ownerId: 'uidB' },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'affectedKeys().hasOnly([title, updatedAt]) && incoming().ownerId == existing().ownerId',
  },
  {
    id: 11,
    name: 'Value Poisoning on Settings',
    operation: 'update',
    path: '/users/uidA/settings/preferences',
    auth: { uid: 'uidA', email_verified: true },
    payload: { speechRate: 99 },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'isValidSettings(incoming(), userId) -> data.speechRate >= 0.75 && data.speechRate <= 1.5',
  },
  {
    id: 12,
    name: 'Unbounded Attachment Array',
    operation: 'create',
    path: '/users/uidA/chats/chat_1/messages/msg_1',
    auth: { uid: 'uidA', email_verified: true },
    payload: {
      ownerId: 'uidA',
      chatId: 'chat_1',
      role: 'user',
      content: 'Overflow',
      attachments: [{}, {}, {}, {}, {}, {}, {}],
      isError: false,
    },
    expected: 'PERMISSION_DENIED',
    enforcedBy: 'data.attachments.size() <= 6',
  },
];
