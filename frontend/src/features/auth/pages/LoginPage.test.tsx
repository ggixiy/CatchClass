import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api/http'
import { I18nProvider } from '@/shared/i18n/I18nContext'
import { translations } from '@/shared/i18n/translations'
import { savePendingJoin } from '@/shared/lib/pendingJoin'
import { login } from '../api/authApi'
import { LoginPage } from './LoginPage'

vi.mock('../api/authApi', () => ({ login: vi.fn() }))

const text = translations.uk

function renderLoginPage() {
    render(
        <I18nProvider>
            <MemoryRouter initialEntries={['/login']} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
                <Routes>
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/profile" element={<p>Сторінка профілю</p>} />
                    <Route path="/join/:publicId" element={<p>Підготовка до заняття</p>} />
                </Routes>
            </MemoryRouter>
        </I18nProvider>,
    )
}

async function fillAndSubmit(email: string, password: string) {
    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Email'), email)
    await user.type(screen.getByLabelText(text.common.password), password)
    await user.click(screen.getByRole('button', { name: text.auth.login.submit }))
    return user
}

describe('LoginPage', () => {
    beforeEach(() => {
        vi.mocked(login).mockReset()
    })

    afterEach(() => {
        cleanup()
        sessionStorage.clear()
    })

    it('після успішного входу переходить до профілю', async () => {
        vi.mocked(login).mockResolvedValue(undefined)
        renderLoginPage()

        await fillAndSubmit('anna@example.com', 'Passw0rd!')

        expect(await screen.findByText('Сторінка профілю')).toBeTruthy()
        expect(login).toHaveBeenCalledWith('anna@example.com', 'Passw0rd!')
    })

    it('повертає до заняття, за посиланням на яке людина прийшла до входу', async () => {
        savePendingJoin({ publicId: '123456789', password: 'ABC123' })
        vi.mocked(login).mockResolvedValue(undefined)
        renderLoginPage()
        expect(screen.getByText(/123456789/)).toBeTruthy()

        await fillAndSubmit('anna@example.com', 'Passw0rd!')

        expect(await screen.findByText('Підготовка до заняття')).toBeTruthy()
    })

    it('показує повідомлення сервера, якщо пароль неправильний', async () => {
        vi.mocked(login).mockRejectedValue(new ApiError({ status: 401, detail: 'Неправильний email або пароль' }))
        renderLoginPage()

        await fillAndSubmit('anna@example.com', 'wrong')

        expect(await screen.findByText('Неправильний email або пароль')).toBeTruthy()
        expect(screen.queryByText('Сторінка профілю')).toBeNull()
    })

    it('показує загальне повідомлення, якщо сервер недоступний', async () => {
        vi.mocked(login).mockRejectedValue(new TypeError('Failed to fetch'))
        renderLoginPage()

        await fillAndSubmit('anna@example.com', 'Passw0rd!')

        expect(await screen.findByText(text.auth.login.error)).toBeTruthy()
    })

    it('дозволяє показати й знову сховати введений пароль', async () => {
        renderLoginPage()
        const user = userEvent.setup()
        const input = screen.getByLabelText(text.common.password) as HTMLInputElement
        expect(input.type).toBe('password')

        await user.click(screen.getByRole('button', { name: text.common.showPassword }))
        expect(input.type).toBe('text')

        await user.click(screen.getByRole('button', { name: text.common.hidePassword }))
        expect(input.type).toBe('password')
    })

    it('містить посилання на реєстрацію та відновлення пароля', () => {
        renderLoginPage()

        expect(screen.getByRole('link', { name: text.auth.login.noAccount }).getAttribute('href')).toBe('/signup')
        expect(screen.getByRole('link', { name: text.auth.login.forgot }).getAttribute('href')).toBe('/forgot-password')
    })
})
