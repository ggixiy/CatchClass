import { describe, expect, it } from 'vitest'
import { generateMeetingPassword } from './meetingApi'

const ALPHABET = /^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]+$/

describe('generateMeetingPassword', () => {
    it('за замовчуванням генерує пароль із 6 символів', () => {
        expect(generateMeetingPassword()).toHaveLength(6)
    })

    it('враховує задану довжину', () => {
        expect(generateMeetingPassword(10)).toHaveLength(10)
    })

    it('не використовує символи, які легко сплутати (0, O, 1, I)', () => {
        for (let i = 0; i < 200; i++) {
            expect(generateMeetingPassword()).toMatch(ALPHABET)
        }
    })

    it('генерує різні паролі', () => {
        const passwords = new Set(Array.from({ length: 100 }, () => generateMeetingPassword()))
        expect(passwords.size).toBeGreaterThan(95)
    })
})
