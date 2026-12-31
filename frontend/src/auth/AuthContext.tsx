import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { clearStoredToken, getStoredToken, storeToken } from '../api/client'
import { AuthContext } from './auth-context'
import { decodeJwtUser } from './token'
import type { AuthUser } from '../types/auth'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(() =>
    decodeJwtUser(getStoredToken() ?? ''),
  )

  const logout = useCallback(() => {
    clearStoredToken()
    setUser(null)
  }, [])

  const loginWithToken = useCallback((token: string) => {
    const nextUser = decodeJwtUser(token)
    if (!nextUser) {
      clearStoredToken()
      setUser(null)
      return
    }
    storeToken(token)
    setUser(nextUser)
  }, [])

  useEffect(() => {
    const unauthorized = () => logout()
    window.addEventListener('auth:unauthorized', unauthorized)
    return () => window.removeEventListener('auth:unauthorized', unauthorized)
  }, [logout])

  useEffect(() => {
    if (!user) return
    const timeout = window.setTimeout(logout, Math.max(0, user.expiresAt - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [logout, user])

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: user !== null,
      loginWithToken,
      logout,
    }),
    [loginWithToken, logout, user],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
