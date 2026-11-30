import { describe, expect, it } from 'vitest'
import { toLocalDateKey } from './localDate'

describe('toLocalDateKey', () => {
    it('повертає дату у форматі РРРР-ММ-ДД', () => {
        expect(toLocalDateKey(new Date(2026, 2, 5, 12, 0))).toBe('2026-03-05')
    })

    it('додає нулі до місяця та дня', () => {
        expect(toLocalDateKey(new Date(2026, 0, 9, 8, 0))).toBe('2026-01-09')
    })

    it('бере локальну дату, а не UTC: заняття о 01:00 лишається у свій день', () => {
        expect(toLocalDateKey(new Date(2026, 5, 15, 1, 0))).toBe('2026-06-15')
    })

    it('приймає рядок з датою', () => {
        expect(toLocalDateKey('2026-12-31T12:00:00')).toBe('2026-12-31')
    })
})
