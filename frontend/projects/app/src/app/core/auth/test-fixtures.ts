import { Role, TokenResponse, User } from './auth.models';

export function testUser(role: Role, overrides: Partial<User> = {}): User {
  return {
    id: 1,
    email: `${role.toLowerCase()}@demo.cl`,
    displayName: 'María González',
    roles: [role],
    enabled: true,
    ...overrides,
  };
}

export function tokenResponse(role: Role, accessToken = 'access-1'): TokenResponse {
  return { accessToken, tokenType: 'Bearer', expiresIn: 900, user: testUser(role) };
}
