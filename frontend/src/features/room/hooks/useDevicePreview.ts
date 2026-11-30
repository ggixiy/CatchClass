import { useCallback, useEffect, useRef, useState } from 'react'
import { createLocalAudioTrack, createLocalVideoTrack, LocalAudioTrack, LocalVideoTrack } from 'livekit-client'
import { useI18n } from '@/shared/i18n/I18nContext'

interface DevicePreviewOptions {
    initialCamOn?: boolean
    initialMicOn?: boolean
}

/**
 * Керує камерою й мікрофоном на екранах перед входом у кімнату («Перевірка пристроїв»
 * і «Кімната очікування»): вмикання, вимкнення, вибір пристрою та прив'язка відео до елемента.
 *
 * Пристрої за замовчуванням вимкнені: доступ до них запитується, лише коли людина сама
 * натискає кнопку. Початковий стан можна передати через параметри, щоб продовжити з того,
 * що було вибрано на попередньому екрані.
 *
 * Відеотрек прикріплюється до елемента в ефекті, а не одразу після зміни стану: у момент
 * виклику елемент `<video>` ще не змонтовано, тож `videoRef.current` дорівнює null.
 */
export function useDevicePreview({ initialCamOn = false, initialMicOn = false }: DevicePreviewOptions = {}) {
    const { t } = useI18n()
    const videoRef = useRef<HTMLVideoElement>(null)
    const [videoTrack, setVideoTrack] = useState<LocalVideoTrack | null>(null)
    const [audioTrack, setAudioTrack] = useState<LocalAudioTrack | null>(null)
    const [camOn, setCamOn] = useState(false)
    const [micOn, setMicOn] = useState(false)
    const [camDeviceId, setCamDeviceId] = useState<string>()
    const [micDeviceId, setMicDeviceId] = useState<string>()
    const [deviceError, setDeviceError] = useState<string | null>(null)

    async function startCam(deviceId?: string, isCancelled: () => boolean = () => false) {
        try {
            const track = await createLocalVideoTrack(deviceId ? { deviceId } : undefined)
            if (isCancelled()) {
                track.stop()
                return
            }
            setVideoTrack(track)
            setCamOn(true)
        } catch {
            setDeviceError(t('device.cameraError'))
        }
    }

    async function startMic(deviceId?: string, isCancelled: () => boolean = () => false) {
        try {
            const track = await createLocalAudioTrack(deviceId ? { deviceId } : undefined)
            if (isCancelled()) {
                track.stop()
                return
            }
            setAudioTrack(track)
            setMicOn(true)
        } catch {
            setDeviceError(t('device.micError'))
        }
    }

    useEffect(() => {
        let cancelled = false
        const isCancelled = () => cancelled
        async function setup() {
            if (initialCamOn) await startCam(undefined, isCancelled)
            if (initialMicOn) await startMic(undefined, isCancelled)
        }
        void setup()
        return () => { cancelled = true }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [])

    useEffect(() => {
        return () => {
            videoTrack?.stop()
            audioTrack?.stop()
        }
    }, [videoTrack, audioTrack])

    useEffect(() => {
        if (videoTrack && videoRef.current) {
            videoTrack.attach(videoRef.current)
        }
        return () => {
            videoTrack?.detach()
        }
    }, [videoTrack])

    async function toggleCam() {
        setDeviceError(null)
        if (!camOn) {
            await startCam(camDeviceId)
            return
        }
        videoTrack?.stop()
        setVideoTrack(null)
        setCamOn(false)
    }

    async function toggleMic() {
        setDeviceError(null)
        if (!micOn) {
            await startMic(micDeviceId)
            return
        }
        audioTrack?.stop()
        setAudioTrack(null)
        setMicOn(false)
    }

    async function changeCamDevice(deviceId: string) {
        setCamDeviceId(deviceId)
        await videoTrack?.restartTrack({ deviceId })
    }

    async function changeMicDevice(deviceId: string) {
        setMicDeviceId(deviceId)
        await audioTrack?.restartTrack({ deviceId })
    }

    const stopPreview = useCallback(() => {
        videoTrack?.stop()
        audioTrack?.stop()
        setVideoTrack(null)
        setAudioTrack(null)
        setCamOn(false)
        setMicOn(false)
    }, [videoTrack, audioTrack])

    return {
        videoRef, audioTrack, camOn, micOn, camDeviceId, micDeviceId, deviceError,
        toggleCam, toggleMic, changeCamDevice, changeMicDevice, stopPreview,
    }
}
