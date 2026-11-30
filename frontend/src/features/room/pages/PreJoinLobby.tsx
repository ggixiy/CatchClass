import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { ApiError } from '@/shared/api/http'
import { useI18n } from '@/shared/i18n/I18nContext'
import { joinRoom } from '../api/roomApi'
import { DevicePreview } from '../components/DevicePreview'
import { useDevicePreview } from '../hooks/useDevicePreview'

interface PreJoinLocationState {
    publicId: string
    password: string
}

// Проміжний екран перед входом у кімнату: тут і організатор, і гість перевіряють
// камеру/мікрофон і лише після натискання «Приєднатися» ми фактично звертаємось
// до сервера. Раніше організатор минав цей крок і потрапляв у LiveKit одразу —
// це і є той баг, який тут виправлено: тепер прев'ю отримують обидві ролі однаково.
//
// Камера й мікрофон за замовчуванням ВИМКНЕНІ — доступ до пристрою запитується
// лише в момент, коли людина сама натискає «Увімкнути камеру/мікрофон», а не одразу
// при відкритті сторінки. Обраний стан (увімкнено/вимкнено) переноситься далі —
// або прямо в конференцію, або в кімнату очікування — щоб пристрої не "оживали"
// самі по собі після фактичного приєднання.
export function PreJoinLobby() {
    const { t } = useI18n()
    const location = useLocation()
    const navigate = useNavigate()
    const state = location.state as PreJoinLocationState | undefined
    const preview = useDevicePreview()
    const { camOn, micOn, stopPreview } = preview

    const [joinError, setJoinError] = useState<string | null>(null)
    const [joining, setJoining] = useState(false)

    useEffect(() => {
        if (!state?.publicId) {
            navigate('/')
        }
    }, [state, navigate])

    async function handleJoin() {
        if (!state?.publicId) return
        setJoinError(null)
        setJoining(true)
        try {
            const result = await joinRoom(state.publicId, state.password)
            // Прев'ю більше не потрібне — або переходимо в кімнату, або чекаємо організатора.
            stopPreview()
            if (result.status === 'ADMITTED') {
                navigate(`/room/${result.meetingId}`, {
                    state: {
                        accessToken: result.accessToken, serverUrl: result.serverUrl,
                        roomName: result.roomName, isHost: result.isHost, camOn, micOn,
                    },
                })
            } else {
                navigate(`/waiting/${result.meetingId}`, { state: { camOn, micOn } })
            }
        } catch (err) {
            setJoinError(err instanceof ApiError ? err.message : t('prejoin.joinError'))
            setJoining(false)
        }
    }

    return (
        <main className="page-media">
            <h1>{t('prejoin.title')}</h1>
            {preview.deviceError && <p className="error">{preview.deviceError}</p>}
            {joinError && <p className="error">{joinError}</p>}
            <DevicePreview preview={preview} />

            <p className="hint">{t('prejoin.defaultHint')}</p>
            <div className="form-actions">
                <button type="button" className="btn-primary" onClick={handleJoin} disabled={joining}>
                    {joining ? t('prejoin.joining') : t('prejoin.join')}
                </button>
                <button type="button" className="btn-secondary" onClick={() => navigate('/')} disabled={joining}>
                    {t('common.cancel')}
                </button>
            </div>
        </main>
    )
}
