export type UserRole = 'USER' | 'SUPPORT' | 'ADMIN'

export interface LoginRequest {
  email: string
  password: string
}

export interface RegisterRequest {
  email: string
  password: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
}

export interface AuthUser {
  email: string
  role: UserRole
  expiresAt: number
}
