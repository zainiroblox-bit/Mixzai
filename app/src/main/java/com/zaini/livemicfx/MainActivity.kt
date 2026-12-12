package com.zaini.livemicfx

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {

    private var isRunning = false
    private var gainLevel = 1.5f
    private var echoMix = 0.0f
    private var effectMode = 0 // 0: Normal, 1: Karaoke Echo, 2: Robot, 3: Deep Bass

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(0xFF0F172A.toInt())
        }

        val title = TextView(this).apply {
            text = "LIVE MIC BLUETOOTH PRO"
            textSize = 22f
            setTextColor(0xFF38BDF8.toInt())
        }

        val statusText = TextView(this).apply {
            text = "Status: MATI (Pastikan Bluetooth LENYES tersambung)"
            textSize = 14f
            setTextColor(0xFF94A3B8.toInt())
            setPadding(0, 12, 0, 36)
        }

        val btnToggle = Button(this).apply {
            text = "MULAI MIC"
            textSize = 18f
            setBackgroundColor(0xFF22C55E.toInt())
            setTextColor(0xFFFFFFFF.toInt())
        }

        val gainLabel = TextView(this).apply {
            text = "Penguat Suara (Gain): 150%"
            setTextColor(0xFFE2E8F0.toInt())
            setPadding(0, 40, 0, 8)
        }

        val seekGain = SeekBar(this).apply {
            max = 300
            progress = 150
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    gainLevel = p / 100f
                    gainLabel.text = "Penguat Suara (Gain): $p%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val echoLabel = TextView(this).apply {
            text = "Efek Gema / Echo Karaoke: 0%"
            setTextColor(0xFFE2E8F0.toInt())
            setPadding(0, 32, 0, 8)
        }

        val seekEcho = SeekBar(this).apply {
            max = 70
            progress = 0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    echoMix = p / 100f
                    echoLabel.text = "Efek Gema / Echo Karaoke: $p%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val fxLabel = TextView(this).apply {
            text = "Pilih Efek Suara:"
            setTextColor(0xFFE2E8F0.toInt())
            setPadding(0, 32, 0, 8)
        }

        val spinnerFx = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Normal (Jernih)", "Karaoke (Gema)", "Robot / Megaphone", "Deep Voice (Berat)")
            )
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                    effectMode = pos
                    if (pos == 1 && seekEcho.progress == 0) {
                        seekEcho.progress = 40
                    }
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(btnToggle)
        layout.addView(gainLabel)
        layout.addView(seekGain)
        layout.addView(echoLabel)
        layout.addView(seekEcho)
        layout.addView(fxLabel)
        layout.addView(spinnerFx)
        setContentView(layout)

        btnToggle.setOnClickListener {
            if (!isRunning) {
                isRunning = true
                btnToggle.text = "BERHENTI"
                btnToggle.setBackgroundColor(0xFFEF4444.toInt())
                statusText.text = "Status: LIVE • Output ke Bluetooth Media"
                startAudioEngine()
            } else {
                isRunning = false
                btnToggle.text = "MULAI MIC"
                btnToggle.setBackgroundColor(0xFF22C55E.toInt())
                statusText.text = "Status: MATI"
            }
        }
    }

    private fun startAudioEngine() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val btDevice = audioManager.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            }
            if (btDevice != null) {
                audioManager.setCommunicationDevice(btDevice)
            }
        }

        val sampleRate = 44100
        val minBufSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBufSize
        )

        val player = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        thread(start = true) {
            val buffer = ShortArray(minBufSize / 2)
            val delayBuffer = ShortArray(sampleRate / 4)
            var delayIdx = 0
            var phase = 0.0

            recorder.startRecording()
            player.play()

            while (isRunning) {
                val readCount = recorder.read(buffer, 0, buffer.size)
                if (readCount > 0) {
                    for (i in 0 until readCount) {
                        var sample = buffer[i].toFloat() * gainLevel

                        when (effectMode) {
                            2 -> {
                                val mod = kotlin.math.sin(2.0 * Math.PI * 55.0 * phase / sampleRate)
                                sample *= mod.toFloat()
                                phase += 1.0
                            }
                            3 -> {
                                sample = (sample * 1.4f).coerceIn(-28000f, 28000f)
                            }
                        }

                        if (echoMix > 0.01f) {
                            val delayedSample = delayBuffer[delayIdx].toFloat()
                            sample += delayedSample * echoMix
                            delayBuffer[delayIdx] = sample.coerceIn(-32767f, 32767f).toInt().toShort()
                            delayIdx = (delayIdx + 1) % delayBuffer.size
                        }

                        buffer[i] = max(-32767f, min(32767f, sample)).toInt().toShort()
                    }
                    player.write(buffer, 0, readCount)
                }
            }

            recorder.stop()
            recorder.release()
            player.stop()
            player.release()
        }
    }
}
