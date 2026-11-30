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

type SavedChoice = (enabled: boolean, isUserInitiated: boolean) => void | null

interface TrackToggleProps {
    source: Track.Source
    showIcon?: boolean
    captureOptions?: Record<string, unknown>
    onChange?: (enabled: boolean, isUserInitiated: boolean) => void
    children?: React.ReactNode
}

const TrackToggle = TrackToggleBase as unknown as (props: TrackToggleProps) => JSX.Element
const StartMediaButton = StartMediaButtonBase as unknown as (props: { label?: string }) => JSX.Element

const PUBLISH_SOURCE_ID: Record<string, number> = {
    [Track.Source.Camera]: 1,
    [Track.Source.Microphone]: 2,
    [Track.Source.ScreenShare]: 3,
}

const canShareScreen = typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getDisplayMedia

interface DeviceGroupProps {
    source: Track.Source.Microphone | Track.Source.Camera
    kind: 'audioinput' | 'videoinput'
    label: string
    onToggle: SavedChoice
    onDeviceChange: (deviceId: string) => void
}

function DeviceGroup({ source, kind, label, onToggle, onDeviceChange }: DeviceGroupProps) {
    return (
        <div className="lk-button-group">
            <TrackToggle source={source} showIcon onChange={onToggle}>{label}</TrackToggle>
            <div className="lk-button-group-menu">
                <MediaDeviceMenu kind={kind} onActiveDeviceChange={(_kind, id) => onDeviceChange(id ?? 'default')} />
            </div>
        </div>
    )
}

/**
 * Панель керування кімнатою (мікрофон, камера, демонстрація екрана) з перекладеними підписами.
 * Замінює ControlBar із @livekit/components-react, чиї підписи вшито англійською;
 * розмітка, CSS-класи й перевірка прав публікації лишаються такими самими.
 */
export function LocalizedControlBar() {
    const { t } = useI18n()
    const permissions = useLocalParticipantPermissions()
    const [screenSharing, setScreenSharing] = React.useState(false)
    const {
        saveAudioInputEnabled,
        saveVideoInputEnabled,
        saveAudioInputDeviceId,
        saveVideoInputDeviceId,
    } = usePersistentUserChoices({ preventSave: false })

    const canPublish = (source: Track.Source) =>
        !!permissions
        && permissions.canPublish
        && (permissions.canPublishSources.length === 0 || permissions.canPublishSources.includes(PUBLISH_SOURCE_ID[source]))

    const saveIfUserInitiated = (save: (enabled: boolean) => void): SavedChoice =>
        (enabled, isUserInitiated) => (isUserInitiated ? save(enabled) : null)

    return (
        <div className="lk-control-bar">
            {canPublish(Track.Source.Microphone) && (
                <DeviceGroup
                    source={Track.Source.Microphone}
                    kind="audioinput"
                    label={t('device.microphone')}
                    onToggle={saveIfUserInitiated(saveAudioInputEnabled)}
                    onDeviceChange={saveAudioInputDeviceId}
                />
            )}
            {canPublish(Track.Source.Camera) && (
                <DeviceGroup
                    source={Track.Source.Camera}
                    kind="videoinput"
                    label={t('device.camera')}
                    onToggle={saveIfUserInitiated(saveVideoInputEnabled)}
                    onDeviceChange={saveVideoInputDeviceId}
                />
            )}
            {canPublish(Track.Source.ScreenShare) && canShareScreen && (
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
