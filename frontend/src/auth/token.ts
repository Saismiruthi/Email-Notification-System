import type { AuthUser, UserRole } from '../types/auth'

interface JwtClaims {
  sub?: string
  role?: string
  exp?: number
}

export function decodeJwtUser(token: string): AuthUser | null {
  try {
    const parts = token.split('.')
    if (parts.length !== 3) return null

    const payload = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const decoded = JSON.parse(atob(payload)) as JwtClaims
    if (!decoded.sub || !decoded.role || !decoded.exp) return null

    const role = decoded.role as UserRole
    if (!['USER', 'SUPPORT', 'ADMIN'].includes(role)) return null
    if (decoded.exp * 1000 <= Date.now()) return null

    return { email: decoded.sub, role, expiresAt: decoded.exp * 1000 }
  } catch {
    return null
  }
}
