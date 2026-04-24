package com.nextvm.core.audio.di



import  com.nextvm.core.audio.AudioCaptureSession
import com.nextvm.core.audio.AudioPlaybackSession
import com.nextvm.core.audio.BluetoothScoManager
import com.nextvm.core.audio.VoiceChangerEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AudioModule {

    @Provides
    @Singleton
    fun provideAudioCaptureSession(): AudioCaptureSession = AudioCaptureSession()

    @Provides
    @Singleton
    fun provideAudioPlaybackSession(): AudioPlaybackSession = AudioPlaybackSession()

    @Provides
    @Singleton
    fun provideBluetoothScoManager(): BluetoothScoManager = BluetoothScoManager()

    @Provides
    @Singleton
    fun provideVoiceChangerEngine(
        captureSession: AudioCaptureSession,
        playbackSession: AudioPlaybackSession,
        bluetoothScoManager: BluetoothScoManager
    ): VoiceChangerEngine = VoiceChangerEngine(
        captureSession, playbackSession, bluetoothScoManager
    )
}
