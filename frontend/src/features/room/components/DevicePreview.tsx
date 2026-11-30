import { useI18n } from '@/shared/i18n/I18nContext'
import { DeviceToggles } from './DeviceToggles'
import { MicLevelMeter } from './MicLevelMeter'
import type { useDevicePreview } from '../hooks/useDevicePreview'

type DevicePreviewState = ReturnType<typeof useDevicePreview>

interface DevicePreviewProps {
    preview: DevicePreviewState
}

/**
 * Область перегляду камери з кнопками керування пристроями й індикатором рівня мікрофона.
 * Спільна для екранів «Перевірка пристроїв» і «Кімната очікування».
 */
export function DevicePreview({ preview }: DevicePreviewProps) {
    const { t } = useI18n()
    return (
        <>
            <div className="preview-box">
                {preview.camOn
                    ? <video ref={preview.videoRef} autoPlay muted playsInline className="preview-video" />
                    : <div className="camera-off-note">{t('device.cameraOff')}</div>}
            </div>
            <DeviceToggles
                camOn={preview.camOn} micOn={preview.micOn}
                onToggleCam={preview.toggleCam} onToggleMic={preview.toggleMic}
                camDeviceId={preview.camDeviceId} micDeviceId={preview.micDeviceId}
                onCamDeviceChange={preview.changeCamDevice} onMicDeviceChange={preview.changeMicDevice}
            />
            {preview.micOn && <MicLevelMeter track={preview.audioTrack} />}
            {preview.micOn && <p className="hint">{t('device.micHint')}</p>}
        </>
    )
}
