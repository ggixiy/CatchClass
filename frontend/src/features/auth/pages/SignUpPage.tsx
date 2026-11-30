import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useI18n } from '@/shared/i18n/I18nContext'
import { readPendingJoin } from '@/shared/lib/pendingJoin'
import { register } from '../api/authApi'
import { AuthForm, EmailField, PasswordField, TextField } from '../components/AuthForm'
import { AuthLayout } from '../components/AuthLayout'
import { useAuthSubmit, useRedirectAfterAuth } from '../hooks/useAuthSubmit'

export function SignUpPage() {
    const { t } = useI18n()
    const [email, setEmail] = useState('')
    const [displayName, setDisplayName] = useState('')
    const [password, setPassword] = useState('')
    const pendingJoin = readPendingJoin()
    const { error, handleSubmit } = useAuthSubmit({
        action: () => register(email, displayName, password),
        onSuccess: useRedirectAfterAuth(),
        fallbackError: t('auth.signup.error'),
    })

    return (
        <AuthLayout visualText={t('auth.visual.signup')} title={t('auth.signup.title')} subtitle={t('auth.signup.subtitle')}>
            {pendingJoin && <p className="hint">{t('auth.joinBanner', { id: pendingJoin.publicId })}</p>}
            <AuthForm error={error} onSubmit={handleSubmit} submitLabel={t('auth.signup.submit')}>
                <EmailField value={email} onChange={(e) => setEmail(e.target.value)} />
                <TextField label={t('auth.signup.namePlaceholder')} value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
                <PasswordField value={password} onChange={(e) => setPassword(e.target.value)} hint={t('auth.signup.passwordHint')} />
            </AuthForm>
            <p className="auth-links"><Link to="/login">{t('auth.signup.haveAccount')}</Link></p>
        </AuthLayout>
    )
}
