import { beforeEach, describe, expect, it } from 'vitest'
import { tokenStore } from './tokenStore'

describe('tokenStore', () => {
    beforeEach(() => tokenStore.setAccessToken(null))

    it('на початку токена немає', () => {
        expect(tokenStore.getAccessToken()).toBeNull()
    })

    it('зберігає та повертає токен', () => {
        tokenStore.setAccessToken('abc.def.ghi')
        expect(tokenStore.getAccessToken()).toBe('abc.def.ghi')
    })

    it('очищується значенням null (вихід із системи)', () => {
        tokenStore.setAccessToken('abc.def.ghi')
        tokenStore.setAccessToken(null)
        expect(tokenStore.getAccessToken()).toBeNull()
    })

    it('не використовує localStorage', () => {
        const store: Record<string, string> = {}
        const fake = {
            setItem: (k: string, v: string) => { store[k] = v },
            getItem: (k: string) => store[k] ?? null,
        }
        globalThis.localStorage = fake as unknown as Storage
        tokenStore.setAccessToken('secret')
        expect(Object.keys(store)).toHaveLength(0)
    })
})
