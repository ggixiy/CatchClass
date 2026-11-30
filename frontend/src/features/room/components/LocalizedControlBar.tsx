import * as React from 'react'
import { Track } from 'livekit-client'
import {
    MediaDeviceMenu,
    StartMediaButton as StartMediaButtonBase,
    TrackToggle as TrackToggleBase,
    useLocalParticipantPermissions,
    usePersistentUserChoices,
} from '@livekit/components-react'
import { useI18n } from '@/shared/i18n/I18nContext'

// Власна заміна <ControlBar/> з @livekit/components-react: у бібліотеці підписи кнопок
// («Microphone», «Camera», «Share screen») вшиті англійською і не перекладаються.
// Розмітка й CSS-класи (lk-control-bar, lk-button-group, lk-button-group-menu) ті самі,
// що в оригіналі, тож зовнішній вигляд і логіка прав (хто може публікувати
// мікрофон/камеру/екран) лишаються без змін; змінюється лише текст.
// Той самий обхід типів React 18 vs React 19, що й для ParticipantTile у RoomStage:
// компоненти бібліотеки повертають `ReactNode`, а наш React 18 вимагає `Element | null`.
const TrackToggle = TrackToggleBase as unknown as (props: {
    source: Track.Source
    showIcon?: boolean
    captureOptions?: Record<string, unknown>
    onChange?: (enabled: boolean, isUserInitiated: boolean) => void
    children?: React.ReactNode
}) => JSX.Element
const StartMediaButton = StartMediaButtonBase as unknown as (props: { label?: string }) => JSX.Element

const SOURCE_ID: Record<string, number> = {
    [Track.Source.Camera]: 1,
    [Track.Source.Microphone]: 2,
    [Track.Source.ScreenShare]: 3,
}

const canShareScreen = typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getDisplayMedia

export function LocalizedControlBar() {
    const { t } = useI18n()
    const permissions = useLocalParticipantPermissions()
    const [screenSharing, setScreenSharing] = React.useState(false)
    const { saveAudioInputEnabled, saveVideoInputEnabled, saveAudioInputDeviceId, saveVideoInputDeviceId } = usePersistentUserChoices({ preventSave: false })

    const can = (source: Track.Source) =>
        !!permissions && permissions.canPublish
        && (permissions.canPublishSources.length === 0 || permissions.canPublishSources.includes(SOURCE_ID[source]))

    const saveMic = React.useCallback((enabled: boolean, isUserInitiated: boolean) => (isUserInitiated ? saveAudioInputEnabled(enabled) : null), [saveAudioInputEnabled])
    const saveCam = React.useCallback((enabled: boolean, isUserInitiated: boolean) => (isUserInitiated ? saveVideoInputEnabled(enabled) : null), [saveVideoInputEnabled])

    return (
        <div className="lk-control-bar">
            {can(Track.Source.Microphone) && (
                <div className="lk-button-group">
                    <TrackToggle source={Track.Source.Microphone} showIcon onChange={saveMic}>{t('device.microphone')}</TrackToggle>
                    <div className="lk-button-group-menu">
                        <MediaDeviceMenu kind="audioinput" onActiveDeviceChange={(_kind, id) => saveAudioInputDeviceId(id ?? 'default')} />
                    </div>
                </div>
            )}
            {can(Track.Source.Camera) && (
                <div className="lk-button-group">
                    <TrackToggle source={Track.Source.Camera} showIcon onChange={saveCam}>{t('device.camera')}</TrackToggle>
                    <div className="lk-button-group-menu">
                        <MediaDeviceMenu kind="videoinput" onActiveDeviceChange={(_kind, id) => saveVideoInputDeviceId(id ?? 'default')} />
                    </div>
                </div>
            )}
            {can(Track.Source.ScreenShare) && canShareScreen && (
                <TrackToggle
                    source={Track.Source.ScreenShare}
                    captureOptions={{ audio: true, selfBrowserSurface: 'include' }}
                    showIcon
                    onChange={setScreenSharing}
                >
                    {screenSharing ? t('room.stopShareScreen') : t('room.shareScreen')}
                </TrackToggle>
            )}
            <StartMediaButton label={t('room.startMedia')} />
        </div>
    )
}
