import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, http } from './http'
import { tokenStore } from './tokenStore'

const jsonResponse = (status: number, body: unknown) =>
    new Response(body === undefined ? '' : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

describe('http', () => {
    const fetchMock = vi.fn()

    beforeEach(() => {
        fetchMock.mockReset()
        vi.stubGlobal('fetch', fetchMock)
        tokenStore.setAccessToken('token-1')
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        tokenStore.setAccessToken(null)
    })

    it('надсилає JSON і токен доступу та повертає розібрану відповідь', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(200, { id: 1 }))

        const result = await http<{ id: number }>('/meetings', { method: 'POST', body: { title: 'Лекція' } })

        expect(result).toEqual({ id: 1 })
        const [url, init] = fetchMock.mock.calls[0]
        expect(url).toBe('/api/meetings')
        expect(init.method).toBe('POST')
        expect(init.body).toBe(JSON.stringify({ title: 'Лекція' }))
        expect(init.headers).toMatchObject({ 'Content-Type': 'application/json', Authorization: 'Bearer token-1' })
    })

    it('повертає undefined для порожньої відповіді', async () => {
        fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

        await expect(http('/meetings/1', { method: 'DELETE' })).resolves.toBeUndefined()
    })

    it('перетворює відповідь з помилкою на ApiError з повідомленням сервера', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(409, {
            status: 409, code: 'schedule_conflict', detail: 'У вас уже є заняття на цей час',
        }))

        const error = await http<never>('/meetings', { method: 'POST', body: {} }).catch((e: ApiError) => e)

        expect(error).toBeInstanceOf(ApiError)
        expect(error.message).toBe('У вас уже є заняття на цей час')
        expect(error.problem.code).toBe('schedule_conflict')
    })

    it('після 401 оновлює сесію й повторює запит з новим токеном', async () => {
        fetchMock
            .mockResolvedValueOnce(new Response(null, { status: 401 }))
            .mockResolvedValueOnce(jsonResponse(200, { accessToken: 'token-2' }))
            .mockResolvedValueOnce(jsonResponse(200, { ok: true }))

        const result = await http('/users/me')

        expect(result).toEqual({ ok: true })
        expect(fetchMock).toHaveBeenCalledTimes(3)
        expect(fetchMock.mock.calls[1][0]).toBe('/api/auth/refresh')
        expect(fetchMock.mock.calls[2][1].headers).toMatchObject({ Authorization: 'Bearer token-2' })
    })

    it('не оновлює сесію, якщо 401 — це бізнес-помилка з кодом', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(401, {
            status: 401, code: 'invalid_meeting_credentials', detail: 'Неправильний Meeting ID або пароль',
        }))

        await expect(http('/rooms/join', { method: 'POST', body: {} })).rejects.toBeInstanceOf(ApiError)
        expect(fetchMock).toHaveBeenCalledTimes(1)
    })
})
