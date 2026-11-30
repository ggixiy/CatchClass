import { DependencyList, useLayoutEffect } from 'react'

/** Вертикальна позиція випадного блоку: під полем, а якщо внизу не вистачає місця — над ним. */
export function popoverTop(anchor: DOMRect, height: number): number {
    const below = window.innerHeight - anchor.bottom - 8
    return below >= height || anchor.top < height ? anchor.bottom + 6 : anchor.top - height - 6
}

/**
 * Розставляє випадний блок, коли він відкритий, і перераховує позицію
 * при зміні розміру вікна та прокручуванні будь-якого предка.
 */
export function usePopoverPlacement(open: boolean, place: () => void, deps: DependencyList) {
    useLayoutEffect(() => {
        if (!open) return
        place()
        window.addEventListener('resize', place)
        window.addEventListener('scroll', place, true)
        return () => {
            window.removeEventListener('resize', place)
            window.removeEventListener('scroll', place, true)
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, deps)
}
