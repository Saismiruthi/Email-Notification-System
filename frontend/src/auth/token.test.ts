import { describe, expect, it } from 'vitest'
import { decodeJwtUser } from './token'

function createToken(role: string, expiresAt: number): string {
  const payload = btoa(JSON.stringify({ sub: 'operator@example.com', role, exp: expiresAt }))
  return `header.${payload}.signature`
}

describe('decodeJwtUser', () => {
  it('decodes a valid non-expired JWT payload', () => {
    const user = decodeJwtUser(createToken('ADMIN', Math.floor(Date.now() / 1000) + 3600))
    expect(user).toMatchObject({ email: 'operator@example.com', role: 'ADMIN' })
  })

  it('rejects expired and unsupported-role tokens', () => {
    expect(decodeJwtUser(createToken('ADMIN', Math.floor(Date.now() / 1000) - 1))).toBeNull()
    expect(decodeJwtUser(createToken('OWNER', Math.floor(Date.now() / 1000) + 3600))).toBeNull()
  })
})
