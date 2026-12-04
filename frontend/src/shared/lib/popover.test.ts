import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { popoverTop } from './popover'

const rect = (top: number, bottom: number) => ({ top, bottom } as DOMRect)

describe('popoverTop', () => {
    beforeEach(() => {
        vi.stubGlobal('window', { innerHeight: 800 })
    })

    afterEach(() => {
        vi.unstubAllGlobals()
    })

    it('розміщує список під полем, якщо внизу вистачає місця', () => {
        expect(popoverTop(rect(100, 140), 200)).toBe(146)
    })

    it('розміщує список над полем, якщо внизу місця не вистачає', () => {
        expect(popoverTop(rect(600, 640), 300)).toBe(294)
    })

    it('лишає список під полем, якщо й зверху місця не вистачає', () => {
        expect(popoverTop(rect(150, 190), 700)).toBe(196)
    })
})
