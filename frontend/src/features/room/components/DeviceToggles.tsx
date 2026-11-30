import type { ReactNode } from 'react'
import { useI18n } from '@/shared/i18n/I18nContext'
import { CameraIcon, CameraOffIcon, MicIcon, MicOffIcon } from '@/shared/ui/icons'
import { DeviceSelect } from './DeviceSelect'

interface DeviceTogglesProps {
    camOn: boolean
    micOn: boolean
    onToggleCam: () => void
    onToggleMic: () => void
    camDeviceId: string | undefined
    micDeviceId: string | undefined
    onCamDeviceChange: (deviceId: string) => void
    onMicDeviceChange: (deviceId: string) => void
}

interface DeviceToggleButtonProps {
    pressed: boolean
    onClick: () => void
    icon: ReactNode
    label: string
}

function DeviceToggleButton({ pressed, onClick, icon, label }: DeviceToggleButtonProps) {
    return (
        <button type="button" className="device-toggle" aria-pressed={pressed} onClick={onClick}>
            {icon}
            {label}
        </button>
    )
}

/**
 * Кнопки камери й мікрофона для екранів «Перевірка пристроїв» і «Кімната очікування»:
 * обидві в одному рядку, іконка показує поточний стан, підпис — дію.
 * Списки пристроїв з'являються під кнопками, лише якщо пристроїв кілька.
 */
export function DeviceToggles(props: DeviceTogglesProps) {
    const { t } = useI18n()
    return (
        <>
            <div className="device-buttons">
                <DeviceToggleButton
                    pressed={props.camOn}
                    onClick={props.onToggleCam}
                    icon={props.camOn ? <CameraIcon /> : <CameraOffIcon />}
                    label={props.camOn ? t('device.cameraTurnOff') : t('device.cameraOn')}
                />
                <DeviceToggleButton
                    pressed={props.micOn}
                    onClick={props.onToggleMic}
                    icon={props.micOn ? <MicIcon /> : <MicOffIcon />}
                    label={props.micOn ? t('device.micTurnOff') : t('device.micOn')}
                />
            </div>
            <div className="device-selects">
                <DeviceSelect kind="videoinput" value={props.camDeviceId} onChange={props.onCamDeviceChange} />
                <DeviceSelect kind="audioinput" value={props.micDeviceId} onChange={props.onMicDeviceChange} />
            </div>
        </>
    )
}
