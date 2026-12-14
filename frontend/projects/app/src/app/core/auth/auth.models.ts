export type Role = 'ADMIN' | 'MANAGER' | 'CONTRACTOR';

export interface User {
  id: number;
  email: string;
  displayName: string;
  roles: Role[];
  enabled: boolean;
}

/** POST /api/v1/auth/login and /refresh. The refresh token itself stays in an HttpOnly cookie. */
export interface TokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: User;
}
