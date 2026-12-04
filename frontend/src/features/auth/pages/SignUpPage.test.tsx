import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api/http'
import { I18nProvider } from '@/shared/i18n/I18nContext'
import { translations } from '@/shared/i18n/translations'
import { register } from '../api/authApi'
import { SignUpPage } from './SignUpPage'

vi.mock('../api/authApi', () => ({ register: vi.fn() }))

const text = translations.uk

function renderSignUpPage() {
    render(
        <I18nProvider>
            <MemoryRouter initialEntries={['/signup']} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
                <Routes>
                    <Route path="/signup" element={<SignUpPage />} />
                    <Route path="/profile" element={<p>Сторінка профілю</p>} />
                </Routes>
            </MemoryRouter>
        </I18nProvider>,
    )
}

async function fillAndSubmit() {
    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Email'), 'anna@example.com')
    await user.type(screen.getByLabelText(text.auth.signup.namePlaceholder), 'Анна')
    await user.type(screen.getByLabelText(new RegExp(`^${text.common.password}`)), 'Passw0rd!')
    await user.click(screen.getByRole('button', { name: text.auth.signup.submit }))
}

describe('SignUpPage', () => {
    beforeEach(() => {
        vi.mocked(register).mockReset()
    })

    afterEach(() => {
        cleanup()
    })

    it('реєструє користувача з введеними даними й відкриває профіль', async () => {
        vi.mocked(register).mockResolvedValue(undefined)
        renderSignUpPage()

        await fillAndSubmit()

        expect(await screen.findByText('Сторінка профілю')).toBeTruthy()
        expect(register).toHaveBeenCalledWith('anna@example.com', 'Анна', 'Passw0rd!')
    })

    it('показує помилку, якщо email уже зареєстровано', async () => {
        vi.mocked(register).mockRejectedValue(
            new ApiError({ status: 409, code: 'user_already_exists', detail: 'Користувач з таким email вже існує' }))
        renderSignUpPage()

        await fillAndSubmit()

        expect(await screen.findByText('Користувач з таким email вже існує')).toBeTruthy()
    })

    it('підказує вимоги до пароля ще до відправлення форми', () => {
        renderSignUpPage()

        expect(screen.getByText(text.auth.signup.passwordHint)).toBeTruthy()
        expect(register).not.toHaveBeenCalled()
    })
})
