import { FormEvent, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError } from '@/shared/api/http'
import { readPendingJoin } from '@/shared/lib/pendingJoin'

interface AuthSubmitOptions {
    action: () => Promise<unknown>
    onSuccess: () => void
    fallbackError: string
    formatError?: (err: ApiError) => string
}

/**
 * Обробник відправлення форми автентифікації: виконує запит, при успіху викликає `onSuccess`,
 * а при помилці показує повідомлення сервера або запасний текст.
 */
export function useAuthSubmit({ action, onSuccess, fallbackError, formatError }: AuthSubmitOptions) {
    const [error, setError] = useState<string | null>(null)

    async function handleSubmit(e: FormEvent) {
        e.preventDefault()
        setError(null)
        try {
            await action()
            onSuccess()
        } catch (err) {
            if (!(err instanceof ApiError)) {
                setError(fallbackError)
            } else {
                setError(formatError ? formatError(err) : err.message)
            }
        }
    }

    return { error, handleSubmit }
}

/**
 * Повертає функцію переходу після входу чи реєстрації: до заняття, до якого людина
 * намагалась приєднатися за посиланням, а за його відсутності — до профілю.
 */
export function useRedirectAfterAuth() {
    const navigate = useNavigate()
    return () => {
        const pending = readPendingJoin()
        navigate(pending ? `/join/${encodeURIComponent(pending.publicId)}` : '/profile', { replace: true })
    }
}
