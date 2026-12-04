import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api/http'
import { tokenStore } from '@/shared/api/tokenStore'
import { forgotPassword, login, logout, register, tryRestoreSession } from './authApi'

const jsonResponse = (status: number, body: unknown) =>
    new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

const token = (accessToken: string) => ({ accessToken, tokenType: 'Bearer', expiresInSeconds: 900 })

describe('authApi', () => {
    const fetchMock = vi.fn()

    beforeEach(() => {
        fetchMock.mockReset()
        vi.stubGlobal('fetch', fetchMock)
        tokenStore.setAccessToken(null)
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        tokenStore.setAccessToken(null)
    })

    it('вхід надсилає облікові дані й зберігає токен доступу в памʼяті', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(200, token('access-1')))

        await login('anna@example.com', 'Passw0rd!')

        const [url, init] = fetchMock.mock.calls[0]
        expect(url).toBe('/api/auth/login')
        expect(init.method).toBe('POST')
        expect(JSON.parse(init.body)).toEqual({ email: 'anna@example.com', password: 'Passw0rd!' })
        expect(tokenStore.getAccessToken()).toBe('access-1')
    })

    it('невдалий вхід не зберігає токен і не пробує оновити сесію', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(401, { status: 401, code: 'invalid_credentials', detail: 'Неправильний email або пароль' }))

        await expect(login('anna@example.com', 'wrong')).rejects.toBeInstanceOf(ApiError)

        expect(tokenStore.getAccessToken()).toBeNull()
        expect(fetchMock).toHaveBeenCalledTimes(1)
    })

    it('реєстрація одразу авторизує користувача', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(201, token('access-2')))

        await register('anna@example.com', 'Анна', 'Passw0rd!')

        expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
            email: 'anna@example.com', displayName: 'Анна', password: 'Passw0rd!',
        })
        expect(tokenStore.getAccessToken()).toBe('access-2')
    })

    it('вихід видаляє токен навіть тоді, коли сервер недоступний', async () => {
        tokenStore.setAccessToken('access-3')
        fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

        await expect(logout()).rejects.toThrow()

        expect(tokenStore.getAccessToken()).toBeNull()
    })

    it('запит на відновлення пароля надсилає лише email', async () => {
        fetchMock.mockResolvedValueOnce(new Response(null, { status: 202 }))

        await forgotPassword('anna@example.com')

        const [url, init] = fetchMock.mock.calls[0]
        expect(url).toBe('/api/auth/forgot-password')
        expect(JSON.parse(init.body)).toEqual({ email: 'anna@example.com' })
    })

    it('відновлює сесію після перезавантаження сторінки за cookie', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse(200, token('restored')))

        await tryRestoreSession()

        expect(fetchMock).toHaveBeenCalledWith('/api/auth/refresh', { method: 'POST', credentials: 'include' })
        expect(tokenStore.getAccessToken()).toBe('restored')
    })
})
