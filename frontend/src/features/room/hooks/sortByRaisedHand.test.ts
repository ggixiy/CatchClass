import { describe, expect, it } from 'vitest'
import { sortByRaisedHand } from './useHandRaisedAt'

const id = (name: string) => name

describe('sortByRaisedHand', () => {
    it('ставить учасників з піднятою рукою першими в порядку підняття', () => {
        const result = sortByRaisedHand(['Анна', 'Олег', 'Ірина', 'Петро'], id, { Петро: 200, Олег: 100 })
        expect(result).toEqual(['Олег', 'Петро', 'Анна', 'Ірина'])
    })

    it('не змінює порядок, якщо ніхто не підняв руку', () => {
        expect(sortByRaisedHand(['Анна', 'Олег', 'Ірина'], id, {})).toEqual(['Анна', 'Олег', 'Ірина'])
    })

    it('не змінює вихідний масив', () => {
        const items = ['Анна', 'Олег']
        sortByRaisedHand(items, id, { Олег: 1 })
        expect(items).toEqual(['Анна', 'Олег'])
    })
})
