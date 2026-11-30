import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { ApiError } from '@/shared/api/http'
import { useI18n } from '@/shared/i18n/I18nContext'
import { resetPassword } from '../api/authApi'
import { AuthForm, PasswordField } from '../components/AuthForm'
import { AuthLayout } from '../components/AuthLayout'
import { useAuthSubmit } from '../hooks/useAuthSubmit'

function firstMessage(err: ApiError): string {
    const fieldError = err.problem.errors && Object.values(err.problem.errors)[0]
    return fieldError ?? err.message
}

export function ResetPasswordPage() {
    const { t } = useI18n()
    const [searchParams] = useSearchParams()
    const token = searchParams.get('token') ?? ''
    const navigate = useNavigate()
    const [password, setPassword] = useState('')
    const { error, handleSubmit } = useAuthSubmit({
        action: () => resetPassword(token, password),
        onSuccess: () => navigate('/login'),
        fallbackError: t('auth.reset.error'),
        formatError: firstMessage,
    })

    if (!token) {
        return (
            <AuthLayout visualText={t('auth.visual.reset')} title={t('auth.reset.invalidTitle')}>
                <p className="error">{t('auth.reset.invalidBody')}</p>
                <p className="auth-links"><Link to="/forgot-password">{t('auth.reset.requestNew')}</Link></p>
            </AuthLayout>
        )
    }

    return (
        <AuthLayout visualText={t('auth.visual.reset')} title={t('auth.reset.title')} subtitle={t('auth.reset.hint')}>
            <AuthForm error={error} onSubmit={handleSubmit} submitLabel={t('auth.reset.submit')}>
                <PasswordField label={t('auth.reset.placeholder')} value={password} onChange={(e) => setPassword(e.target.value)} />
            </AuthForm>
        </AuthLayout>
    )
}
