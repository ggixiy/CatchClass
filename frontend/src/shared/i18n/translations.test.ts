import { describe, expect, it } from 'vitest'
import { translations } from './translations'

function collectKeys(obj: unknown, prefix = ''): string[] {
    if (obj === null || typeof obj !== 'object') return [prefix]
    return Object.entries(obj as Record<string, unknown>).flatMap(([key, value]) =>
        collectKeys(value, prefix ? `${prefix}.${key}` : key),
    )
}

describe('translations', () => {
    it('українська та англійська версії мають однаковий набір ключів', () => {
        expect(collectKeys(translations.en).sort()).toEqual(collectKeys(translations.uk).sort())
    })

    it('жоден переклад не порожній', () => {
        for (const locale of ['uk', 'en'] as const) {
            const empty = collectKeys(translations[locale]).filter((path) => {
                const value = path.split('.').reduce<unknown>((o, k) => (o as Record<string, unknown>)[k], translations[locale])
                return typeof value === 'string' && value.trim() === ''
            })
            expect(empty).toEqual([])
        }
    })
})
