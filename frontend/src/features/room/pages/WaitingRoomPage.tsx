import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import { ApiError } from '@/shared/api/http'
import { useI18n } from '@/shared/i18n/I18nContext'
import { getRoomStatus, leaveWaitingRoom, RoomStatus } from '../api/roomApi'
import { DevicePreview } from '../components/DevicePreview'
import { useDevicePreview } from '../hooks/useDevicePreview'

interface WaitingLocationState {
    camOn?: boolean
    micOn?: boolean
}

export function WaitingRoomPage() {
    const { t } = useI18n()
    const { meetingId } = useParams<{ meetingId: string }>()
    const navigate = useNavigate()
    const location = useLocation()
    const initial = (location.state as WaitingLocationState | undefined) ?? {}
    const preview = useDevicePreview({ initialCamOn: initial.camOn, initialMicOn: initial.micOn })
    const { camOn, micOn, stopPreview } = preview
    const leavingRef = useRef(false)

    const [status, setStatus] = useState<RoomStatus | null>(null)
    const [error, setError] = useState<string | null>(null)
    const [leaving, setLeaving] = useState(false)
    const [ended, setEnded] = useState(false)

    async function handleCancel() {
        leavingRef.current = true
        setLeaving(true)
        stopPreview()
        if (meetingId) {
            try {
                await leaveWaitingRoom(meetingId)
            } catch {
                // Навіть якщо запит не пройшов (наприклад, організатор уже встиг щось змінити) —
                // людина все одно хотіла піти, тож просто повертаємо її на головну.
            }
        }
        navigate('/')
    }

    // Опитування статусу кожні 2 секунди — те саме рішення (polling), яке ми обрали раніше.
    useEffect(() => {
        if (!meetingId) return
        let active = true

        async function poll() {
            try {
                const result = await getRoomStatus(meetingId!)
                if (!active || leavingRef.current) return
                setStatus(result)
                if (result.status === 'ENDED') {
                    // Організатор завершив зустріч: далі чекати немає сенсу.
                    leavingRef.current = true
                    stopPreview()
                    setError(null)
                    setEnded(true)
                } else if (result.status === 'ADMITTED') {
                    stopPreview()
                    navigate(`/room/${meetingId}`, {
                        state: {
                            accessToken: result.accessToken, serverUrl: result.serverUrl,
                            roomName: result.roomName, isHost: result.isHost, camOn, micOn,
                        },
                    })
                } else if (result.status === 'DENIED') {
                    setError(t('waitingRoom.deniedError'))
                }
            } catch (err) {
                if (!leavingRef.current) {
                    // Не показуємо сирий текст сервера: або зрозуміле повідомлення, або загальне.
                    const code = err instanceof ApiError ? err.problem.code : undefined
                    setError(code === 'not_in_waiting_room' || code === 'meeting_not_found'
                        ? t('waitingRoom.notInQueue')
                        : t('waitingRoom.statusError'))
                }
            }
        }

        void poll()
        const interval = setInterval(poll, 2000)
        return () => { active = false; clearInterval(interval) }
    }, [meetingId, navigate, stopPreview, camOn, micOn])

    if (ended) {
        return (
            <main className="page">
                <h1>{t('waitingRoom.endedTitle')}</h1>
                <p>{t('waitingRoom.endedText')}</p>
                <div className="form-actions">
                    <button type="button" className="btn-primary" onClick={() => navigate('/')}>{t('waitingRoom.toHome')}</button>
                </div>
            </main>
        )
    }

    const waitingForHost = status?.status === 'WAITING_FOR_HOST'

    return (
        <main className="page-media">
            <h1>{waitingForHost ? t('waitingRoom.hostTitle') : t('waitingRoom.title')}</h1>
            {error && <p className="error">{error}</p>}
            {preview.deviceError && <p className="error">{preview.deviceError}</p>}
            <DevicePreview preview={preview} />

            <p className="hint">
                {status?.roomName && <>{t('waitingRoom.meetingLabel')} <strong>{status.roomName}</strong><br /></>}
                {waitingForHost ? t('waitingRoom.hostHint') : t('waitingRoom.statusHint')}
            </p>

            <div className="form-actions">
                <button type="button" className="btn-secondary" onClick={handleCancel} disabled={leaving}>
                    {leaving ? t('waitingRoom.leaving') : t('waitingRoom.cancel')}
                </button>
            </div>
        </main>
    )
}
