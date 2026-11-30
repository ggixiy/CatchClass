import type { FormEvent } from 'react'
import { useI18n } from '@/shared/i18n/I18nContext'

interface CourseFormProps {
    title: string
    description: string
    onTitleChange: (value: string) => void
    onDescriptionChange: (value: string) => void
    onSubmit: (event: FormEvent<HTMLFormElement>) => void
    onCancel: () => void
}

/** Форма назви й опису курсу, спільна для створення та редагування. */
export function CourseForm(props: CourseFormProps) {
    const { t } = useI18n()
    return (
        <form onSubmit={props.onSubmit} className="stacked-form">
            <label className="field-full">
                {t('courses.nameLabel')}
                <input value={props.title} onChange={(e) => props.onTitleChange(e.target.value)} required maxLength={200} />
            </label>
            <label className="field-full">
                {t('courses.descriptionLabel')}
                <textarea value={props.description} onChange={(e) => props.onDescriptionChange(e.target.value)} />
            </label>
            <div className="form-actions">
                <button type="submit" className="btn-primary">{t('common.save')}</button>
                <button type="button" onClick={props.onCancel}>{t('common.cancel')}</button>
            </div>
        </form>
    )
}
