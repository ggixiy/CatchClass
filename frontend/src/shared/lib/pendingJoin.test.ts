import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { clearPendingJoin, readPendingJoin, savePendingJoin } from './pendingJoin'

function fakeSessionStorage() {
    const data = new Map<string, string>()
    return {
        getItem: (k: string) => data.get(k) ?? null,
        setItem: (k: string, v: string) => void data.set(k, v),
        removeItem: (k: string) => void data.delete(k),
    }
}

describe('pendingJoin', () => {
    beforeEach(() => {
        vi.stubGlobal('sessionStorage', fakeSessionStorage())
        vi.useFakeTimers()
        vi.setSystemTime(new Date('2026-03-02T10:00:00Z'))
    })

    afterEach(() => {
        vi.useRealTimers()
        vi.unstubAllGlobals()
    })

    it('повертає null, якщо нічого не збережено', () => {
        expect(readPendingJoin()).toBeNull()
    })

    it('зберігає та повертає дані зустрічі', () => {
        savePendingJoin({ publicId: '123456789', password: 'abc123' })
        expect(readPendingJoin()).toEqual({ publicId: '123456789', password: 'abc123' })
    })

    it('дані зберігаються, поки не минуло 30 хвилин', () => {
        savePendingJoin({ publicId: '123456789', password: 'abc123' })
        vi.advanceTimersByTime(29 * 60 * 1000)
        expect(readPendingJoin()).not.toBeNull()
    })

    it('дані зникають після 30 хвилин', () => {
        savePendingJoin({ publicId: '123456789', password: 'abc123' })
        vi.advanceTimersByTime(31 * 60 * 1000)
        expect(readPendingJoin()).toBeNull()
    })

    it('очищення видаляє збережені дані', () => {
        savePendingJoin({ publicId: '123456789', password: 'abc123' })
        clearPendingJoin()
        expect(readPendingJoin()).toBeNull()
    })

    it('не падає, якщо сховище недоступне', () => {
        vi.stubGlobal('sessionStorage', undefined)
        expect(() => savePendingJoin({ publicId: '1', password: '' })).not.toThrow()
        expect(readPendingJoin()).toBeNull()
    })
})
