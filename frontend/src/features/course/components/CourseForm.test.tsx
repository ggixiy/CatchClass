import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { I18nProvider } from '@/shared/i18n/I18nContext'
import { translations } from '@/shared/i18n/translations'
import { CourseForm } from './CourseForm'

const text = translations.uk

function renderForm(overrides: Partial<Parameters<typeof CourseForm>[0]> = {}) {
    const props = {
        title: 'Бази даних',
        description: '',
        onTitleChange: vi.fn(),
        onDescriptionChange: vi.fn(),
        onSubmit: vi.fn((event: { preventDefault: () => void }) => event.preventDefault()),
        onCancel: vi.fn(),
        ...overrides,
    }
    render(<I18nProvider><CourseForm {...props} /></I18nProvider>)
    return props
}

describe('CourseForm', () => {
    afterEach(() => {
        cleanup()
    })

    it('передає змінену назву та опис батьківському компоненту', () => {
        const props = renderForm()

        fireEvent.change(screen.getByLabelText(text.courses.nameLabel), { target: { value: 'Мережі' } })
        fireEvent.change(screen.getByLabelText(text.courses.descriptionLabel), { target: { value: 'Осінній семестр' } })

        expect(props.onTitleChange).toHaveBeenCalledWith('Мережі')
        expect(props.onDescriptionChange).toHaveBeenCalledWith('Осінній семестр')
    })

    it('обмежує довжину назви курсу 200 символами, як і сервер', () => {
        renderForm()

        expect(screen.getByLabelText(text.courses.nameLabel).getAttribute('maxlength')).toBe('200')
    })

    it('кнопка «Скасувати» не відправляє форму', () => {
        const props = renderForm()

        fireEvent.click(screen.getByRole('button', { name: text.common.cancel }))

        expect(props.onCancel).toHaveBeenCalledTimes(1)
        expect(props.onSubmit).not.toHaveBeenCalled()
    })

    it('кнопка «Зберегти» відправляє форму', () => {
        const props = renderForm()

        fireEvent.click(screen.getByRole('button', { name: text.common.save }))

        expect(props.onSubmit).toHaveBeenCalledTimes(1)
    })
})
