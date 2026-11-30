import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useI18n } from '@/shared/i18n/I18nContext'
import { forgotPassword } from '../api/authApi'
import { AuthForm, EmailField } from '../components/AuthForm'
import { AuthLayout } from '../components/AuthLayout'
import { useAuthSubmit } from '../hooks/useAuthSubmit'

export function ForgotPasswordPage() {
    const { t } = useI18n()
    const [email, setEmail] = useState('')
    const [sent, setSent] = useState(false)
    const { error, handleSubmit } = useAuthSubmit({
        action: () => forgotPassword(email),
        onSuccess: () => setSent(true),
        fallbackError: t('auth.forgot.error'),
    })

    if (sent) {
        return (
            <AuthLayout visualText={t('auth.visual.forgot')} title={t('auth.forgot.sentTitle')} subtitle={t('auth.forgot.sentBody')}>
                <p className="auth-links"><Link to="/login">{t('auth.forgot.backToLogin')}</Link></p>
            </AuthLayout>
        )
    }

    return (
        <AuthLayout visualText={t('auth.visual.forgot')} title={t('auth.forgot.title')} subtitle={t('auth.forgot.hint')}>
            <AuthForm error={error} onSubmit={handleSubmit} submitLabel={t('auth.forgot.submit')}>
                <EmailField value={email} onChange={(e) => setEmail(e.target.value)} />
            </AuthForm>
            <p className="auth-links"><Link to="/login">{t('auth.forgot.backToLogin')}</Link></p>
        </AuthLayout>
    )
}
