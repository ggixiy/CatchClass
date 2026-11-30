import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useI18n } from '@/shared/i18n/I18nContext'
import { readPendingJoin } from '@/shared/lib/pendingJoin'
import { login } from '../api/authApi'
import { AuthForm, EmailField, PasswordField } from '../components/AuthForm'
import { AuthLayout } from '../components/AuthLayout'
import { useAuthSubmit, useRedirectAfterAuth } from '../hooks/useAuthSubmit'

export function LoginPage() {
    const { t } = useI18n()
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const pendingJoin = readPendingJoin()
    const { error, handleSubmit } = useAuthSubmit({
        action: () => login(email, password),
        onSuccess: useRedirectAfterAuth(),
        fallbackError: t('auth.login.error'),
    })

    return (
        <AuthLayout visualText={t('auth.visual.login')} title={t('auth.login.title')} subtitle={t('auth.login.subtitle')}>
            {pendingJoin && <p className="hint">{t('auth.joinBanner', { id: pendingJoin.publicId })}</p>}
            <AuthForm error={error} onSubmit={handleSubmit} submitLabel={t('auth.login.submit')}>
                <EmailField value={email} onChange={(e) => setEmail(e.target.value)} />
                <PasswordField value={password} onChange={(e) => setPassword(e.target.value)} />
            </AuthForm>
            <p className="auth-links"><Link to="/signup">{t('auth.login.noAccount')}</Link></p>
            <p className="auth-links"><Link to="/forgot-password">{t('auth.login.forgot')}</Link></p>
        </AuthLayout>
    )
}
