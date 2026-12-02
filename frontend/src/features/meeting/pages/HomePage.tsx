import { ApiError } from '@/shared/api/http'
import { EditIcon, RepeatIcon, TrashIcon } from '@/shared/ui/icons'
import { Course, listCourses } from '@/features/course'
import { DeleteOccurrenceDialog } from '../components/DeleteOccurrenceDialog'
import { Modal } from '@/shared/ui/Modal'
import { useI18n } from '@/shared/i18n/I18nContext'
import {
    createInstantMeeting, createMeeting, deleteMeeting, getMeeting, listOccurrences, updateMeeting,
    Meeting, MeetingFormData, MeetingOccurrence,
} from '../api/meetingApi'
import { MeetingDetailsModal } from '../components/MeetingDetailsModal'
import { MonthCalendar } from '../components/MonthCalendar'
import { ScheduleMeetingForm } from '../components/ScheduleMeetingForm'
import { getMyProfile } from '@/features/user'
import { checkRoom } from '@/features/room/api/roomApi'
import { FormEvent, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { tokenStore } from '@/shared/api/tokenStore'
import { toLocalDateKey } from '@/shared/lib/localDate'
import { LandingHero } from '../components/LandingHero'


function monthRange(year: number, month: number) {
    return {
        // Межі місяця — за місцевим часом: інакше заняття о 00:00–02:00 першого числа
        // потрапляють у запит не того місяця.
        from: new Date(year, month, 1).toISOString(),
        to: new Date(year, month + 1, 1).toISOString(),
    }
}

function toDateKey(d: Date) {
    return toLocalDateKey(d)
}

function HomeDashboard() {
    const { t, locale } = useI18n()
    const localeTag = locale === 'uk' ? 'uk-UA' : 'en-US'
    const today = new Date()
    const [year, setYear] = useState(today.getFullYear())
    const [month, setMonth] = useState(today.getMonth())
    const [occurrences, setOccurrences] = useState<MeetingOccurrence[]>([])
    const [selectedDay, setSelectedDay] = useState<string | null>(toDateKey(today))
    const [error, setError] = useState<string | null>(null)

    const [showScheduleForm, setShowScheduleForm] = useState(false)
    const [editingMeeting, setEditingMeeting] = useState<Meeting | null>(null)
    const [detailsMeeting, setDetailsMeeting] = useState<Meeting | null>(null)
    // id миттєвої зустрічі, чиє вікно зараз відкрите: закриття без входу видаляє її.
    const [instantId, setInstantId] = useState<string | null>(null)
    const [displayName, setDisplayName] = useState('')
    const [deletingOccurrence, setDeletingOccurrence] = useState<MeetingOccurrence | null>(null)
    const [courses, setCourses] = useState<Course[]>([])

    const navigate = useNavigate()
    const [joinMeetingId, setJoinMeetingId] = useState('')
    const [joinPassword, setJoinPassword] = useState('')
    const [joinError, setJoinError] = useState<string | null>(null)

    // Більше не звертаємось до /rooms/join тут — спершу ведемо людину на екран
    // перевірки камери/мікрофона (PreJoinLobby), а сам запит на вхід виконується вже там,
    // після того як вона натисне «Приєднатися». Це однаково стосується і організатора, і гостя.
    // Meeting ID і пароль перевіряємо ще тут, на головному екрані: неправильні дані не мають
    // заводити людину на екран камери/мікрофона. Сама перевірка нікого в кімнату не додає.
    async function startJoin(publicId: string, password: string) {
        setJoinError(null)
        try {
            const result = await checkRoom(publicId, password)
            navigate('/prejoin', { state: { publicId, password, title: result.title } })
        } catch (err) {
            setJoinError(err instanceof ApiError ? err.message : t('home.joinCheckError'))
        }
    }

    async function handleJoinExisting(e: FormEvent) {
        e.preventDefault()
        await startJoin(joinMeetingId.trim(), joinPassword)
    }

    useEffect(() => {
        getMyProfile().then((p) => setDisplayName(p.displayName)).catch(() => {})
    }, [])

    function reload() {
        const { from, to } = monthRange(year, month)
        listOccurrences(from, to).then(setOccurrences).catch(() => setError(t('home.loadError')))
    }

    useEffect(reload, [year, month])
    useEffect(() => { listCourses().then(setCourses).catch(() => {}) }, [])
    const ownedCourses = useMemo(() => courses.filter((c) => c.owner), [courses])
    const courseTitle = (id: string | null) => courses.find((c) => c.id === id)?.title

    const occurrencesByDay = useMemo(() => {
        const map = new Map<string, number>()
        for (const occ of occurrences) {
            const key = toLocalDateKey(occ.startTime)
            map.set(key, (map.get(key) ?? 0) + 1)
        }
        return map
    }, [occurrences])

    const dayOccurrences = useMemo(
        () => occurrences.filter((o) => toLocalDateKey(o.startTime) === selectedDay),
        [occurrences, selectedDay],
    )

    function goToPrevMonth() {
        if (month === 0) { setYear((y) => y - 1); setMonth(11) } else { setMonth((m) => m - 1) }
    }
    function goToNextMonth() {
        if (month === 11) { setYear((y) => y + 1); setMonth(0) } else { setMonth((m) => m + 1) }
    }

    async function openDetails(meetingId: string) {
        setError(null)
        try {
            setDetailsMeeting(await getMeeting(meetingId))
        } catch (err) {
            setError(err instanceof ApiError ? err.message : t('home.detailsError'))
        }
    }

    async function openEdit(meetingId: string) {
        setError(null)
        try {
            setEditingMeeting(await getMeeting(meetingId))
        } catch (err) {
            setError(err instanceof ApiError ? err.message : t('home.detailsError'))
        }
    }

    async function handleInlineDelete(occ: MeetingOccurrence) {
        // Повторюване заняття: питаємо, видалити лише це проведення чи всю серію.
        if (occ.recurring) {
            setDeletingOccurrence(occ)
            return
        }
        if (!window.confirm(t('home.confirmDelete'))) return
        setError(null)
        try {
            await deleteMeeting(occ.meetingId)
            reload()
        } catch (err) {
            setError(err instanceof ApiError ? err.message : t('home.deleteError'))
        }
    }

    async function handleCreate(data: MeetingFormData) {
        const created = await createMeeting(data)
        setShowScheduleForm(false)
        reload()
        setDetailsMeeting(created)
    }

    async function handleUpdate(data: MeetingFormData) {
        if (!editingMeeting) return
        const updated = await updateMeeting(editingMeeting.id, data)
        setEditingMeeting(null)
        reload()
        setDetailsMeeting(updated)
    }

    async function closeDetails() {
        const meeting = detailsMeeting
        const discard = meeting !== null && meeting.id === instantId
        setDetailsMeeting(null)
        setInstantId(null)
        if (discard) {
            try { await deleteMeeting(meeting.id) } catch { /* вже видалено */ }
            reload()
        }
    }

    async function handleDelete() {
        if (!detailsMeeting) return
        try {
            await deleteMeeting(detailsMeeting.id)
            setDetailsMeeting(null)
            reload()
        } catch (err) {
            setError(err instanceof ApiError ? err.message : t('home.deleteError'))
        }
    }

    async function handleInstantMeeting() {
        setError(null)
        try {
            const meeting = await createInstantMeeting(t('home.instantTitle', { name: displayName || t('home.instantFallbackName') }))
            reload()
            setInstantId(meeting.id)
            setDetailsMeeting(meeting)
        } catch (err) {
            setError(err instanceof ApiError ? err.message : t('home.instantError'))
        }
    }

    const hour = new Date().getHours()
    const greeting = hour < 5 ? t('home.greetingNight') : hour < 12 ? t('home.greetingMorning') : hour < 18 ? t('home.greetingDay') : t('home.greetingEvening')
    const selectedDayLabel = selectedDay
        ? new Date(`${selectedDay}T00:00:00`).toLocaleDateString(localeTag, { day: 'numeric', month: 'long' })
        : ''

    return (
        <main className="page-wide">
            <div className="home-header hero-block">
                <h1>{greeting}{displayName ? `, ${displayName}` : ''}</h1>
            </div>
            {error && <p className="error">{error}</p>}

            <div className="home-columns">
                <section className="home-column">
                    <div className="card">
                        <div className="calendar-title-row">
                            <h2>{selectedDay ? t('home.lessonsFor', { day: selectedDayLabel }) : t('home.scheduleTitle')}</h2>
                            <button type="button" className="btn-primary schedule-cta" onClick={() => setShowScheduleForm(true)}>{t('home.scheduleButton')}</button>
                        </div>
                        {dayOccurrences.length === 0 && <p className="hint">{t('home.lessonsEmpty')}</p>}
                        <ul className="meeting-list">
                            {dayOccurrences.map((occ) => (
                                <li key={`${occ.meetingId}-${occ.startTime}`} className="meeting-list-item">
                                    <button type="button" className="meeting-list-open" onClick={() => occ.own ? openDetails(occ.meetingId) : startJoin(occ.publicId, '')}>
                                        {new Date(occ.startTime).toLocaleTimeString(localeTag, { hour: '2-digit', minute: '2-digit' })}
                                        {' — '}{occ.title}{occ.recurring && <RepeatIcon className="recurring-icon" size={16} />}
                                        {courseTitle(occ.courseId) && <span className="meeting-course-tag">{courseTitle(occ.courseId)}</span>}
                                    </button>
                                    {occ.own ? (
                                        <div className="meeting-list-actions">
                                            <button type="button" className="icon-button" title={t('common.edit')} onClick={() => openEdit(occ.meetingId)}><EditIcon size={22} /></button>
                                            <button type="button" className="icon-button icon-button-danger" title={t('common.delete')} onClick={() => handleInlineDelete(occ)}><TrashIcon size={22} /></button>
                                        </div>
                                    ) : (
                                        <div className="meeting-list-actions">
                                            <button type="button" className="btn-primary" onClick={() => startJoin(occ.publicId, '')}>{t('meetingDetails.join')}</button>
                                        </div>
                                    )}
                                </li>
                            ))}
                        </ul>
                    </div>

                    <div className="card">
                        <MonthCalendar
                            year={year}
                            month={month}
                            occurrencesByDay={occurrencesByDay}
                            selectedDay={selectedDay}
                            onSelectDay={setSelectedDay}
                            onPrevMonth={goToPrevMonth}
                            onNextMonth={goToNextMonth}
                        />
                    </div>
                </section>

                <section className="home-column">
                    <div className="card join-card">
                        <form onSubmit={handleJoinExisting} className="stacked-form">
                            <h2>{t('home.joinTitle')}</h2>
                            {joinError && <p className="error">{joinError}</p>}
                            <label>
                                Meeting ID
                                <input value={joinMeetingId} onChange={(e) => setJoinMeetingId(e.target.value)} required />
                            </label>
                            <label>
                                {t('home.joinPasswordLabel')}
                                <input value={joinPassword} onChange={(e) => setJoinPassword(e.target.value)} />
                            </label>
                            <button type="submit" className="btn-primary btn-block field-full">{t('home.joinSubmit')}</button>
                        </form>
                    </div>

                    <button type="button" className="btn-primary btn-block card-cta" onClick={handleInstantMeeting}>{t('home.newMeeting')}</button>
                </section>
            </div>

            {showScheduleForm && (
                <Modal title={t('home.scheduleAddTitle')} onClose={() => setShowScheduleForm(false)} wide>
                    <ScheduleMeetingForm
                        initialDate={selectedDay ?? undefined}
                        courses={ownedCourses}
                        onSubmit={handleCreate}
                        onCancel={() => setShowScheduleForm(false)}
                    />
                </Modal>
            )}

            {editingMeeting && (
                <Modal title={t('home.editTitle')} onClose={() => setEditingMeeting(null)} wide>
                    <ScheduleMeetingForm
                        initial={editingMeeting}
                        courses={ownedCourses}
                        onSubmit={handleUpdate}
                        onCancel={() => setEditingMeeting(null)}
                    />
                </Modal>
            )}

            {deletingOccurrence && (
                <DeleteOccurrenceDialog
                    occurrence={deletingOccurrence}
                    onClose={() => setDeletingOccurrence(null)}
                    onDeleted={() => { setDeletingOccurrence(null); reload() }}
                />
            )}

            {detailsMeeting && !editingMeeting && (
                <Modal title={t('home.detailsTitle')} onClose={closeDetails}>
                    <MeetingDetailsModal
                        meeting={detailsMeeting}
                        instant={detailsMeeting.id === instantId}
                        onJoin={() => { setDetailsMeeting(null); setInstantId(null); void startJoin(detailsMeeting.publicId, detailsMeeting.password ?? '') }}
                        onEdit={() => { setEditingMeeting(detailsMeeting); setDetailsMeeting(null) }}
                        onDelete={handleDelete}
                    />
                </Modal>
            )}
        </main>
    )
}

// Гість бачить лендінг, авторизований користувач — свій кабінет із розкладом.
export function HomePage() {
    return tokenStore.getAccessToken() !== null ? <HomeDashboard /> : <LandingHero />
}
