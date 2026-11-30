import type { ChangeEvent, FormEvent, ReactNode } from 'react'
import { useI18n } from '@/shared/i18n/I18nContext'
import { PasswordInput } from '@/shared/ui/PasswordInput'

interface AuthFormProps {
    error: string | null
    onSubmit: (event: FormEvent) => void
    submitLabel: string
    children: ReactNode
}

/** Форма автентифікації: повідомлення про помилку, поля та кнопка відправлення. */
export function AuthForm({ error, onSubmit, submitLabel, children }: AuthFormProps) {
    return (
        <>
            {error && <p className="error">{error}</p>}
            <form onSubmit={onSubmit} className="auth-form">
                {children}
                <button type="submit" className="auth-submit">{submitLabel}</button>
            </form>
        </>
    )
}

interface FieldProps {
    value: string
    onChange: (event: ChangeEvent<HTMLInputElement>) => void
}

export function EmailField({ value, onChange }: FieldProps) {
    return (
        <label className="auth-field">
            <span>Email</span>
            <input type="email" value={value} onChange={onChange} required />
        </label>
    )
}

export function TextField({ label, value, onChange }: FieldProps & { label: string }) {
    return (
        <label className="auth-field">
            <span>{label}</span>
            <input value={value} onChange={onChange} required />
        </label>
    )
}

export function PasswordField({ label, value, onChange, hint }: FieldProps & { label?: string; hint?: string }) {
    const { t } = useI18n()
    return (
        <label className="auth-field">
            <span>{label ?? t('common.password')}</span>
            <PasswordInput value={value} onChange={onChange} required />
            {hint && <small className="hint">{hint}</small>}
        </label>
    )
}
