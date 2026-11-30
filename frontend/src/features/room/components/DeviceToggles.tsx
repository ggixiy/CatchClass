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

// Кнопки камери й мікрофона для екранів «Перевірка пристроїв» та «Кімната очікування»:
// обидві в один рядок з іконками (іконка показує поточний стан, підпис — дію),
// а списки пристроїв (з'являються, лише якщо їх кілька) стоять під ними.
export function DeviceToggles(props: DeviceTogglesProps) {
    const { t } = useI18n()
    return (
        <>
            <div className="device-buttons">
                <button type="button" className="device-toggle" aria-pressed={props.camOn} onClick={props.onToggleCam}>
                    {props.camOn ? <CameraIcon /> : <CameraOffIcon />}
                    {props.camOn ? t('device.cameraTurnOff') : t('device.cameraOn')}
                </button>
                <button type="button" className="device-toggle" aria-pressed={props.micOn} onClick={props.onToggleMic}>
                    {props.micOn ? <MicIcon /> : <MicOffIcon />}
                    {props.micOn ? t('device.micTurnOff') : t('device.micOn')}
                </button>
            </div>
            <div className="device-selects">
                <DeviceSelect kind="videoinput" value={props.camDeviceId} onChange={props.onCamDeviceChange} />
                <DeviceSelect kind="audioinput" value={props.micDeviceId} onChange={props.onMicDeviceChange} />
            </div>
        </>
    )
}
