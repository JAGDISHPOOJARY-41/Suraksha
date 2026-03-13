package com.example.suraksha

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.example.suraksha.databinding.ActivitySosEvidenceBinding
import com.google.android.gms.location.LocationServices
import java.io.File
import java.io.IOException

class SosEvidenceActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySosEvidenceBinding
    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            binding.ivCapturedImage.setImageBitmap(bitmap)
            binding.ivCapturedImage.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySosEvidenceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        startVoiceRecording()
        fetchLocation()

        binding.btnCapture.setOnClickListener {
            takePictureLauncher.launch()
        }

        binding.btnSubmitEmergency.setOnClickListener {
            stopVoiceRecording()
            Toast.makeText(this, "Emergency Submitted with Evidence", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun startVoiceRecording() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            binding.tvVoiceStatus.text = "Voice Permission Missing"
            return
        }

        try {
            audioFile = File(externalCacheDir, "sos_audio.3gp")
            mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
            binding.tvVoiceStatus.text = "Recording Audio..."
        } catch (e: IOException) {
            binding.tvVoiceStatus.text = "Audio Recording Failed"
            e.printStackTrace()
        }
    }

    private fun stopVoiceRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun fetchLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            binding.tvLocationStatus.text = "Location Permission Missing"
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                binding.tvLocationStatus.text = "Location Ready: ${location.latitude}, ${location.longitude}"
            } else {
                binding.tvLocationStatus.text = "GPS Active: Fetching Coordinates..."
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopVoiceRecording()
    }
}
