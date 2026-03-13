package com.example.suraksha

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telephony.SmsManager
import android.view.animation.AnimationUtils
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.suraksha.databinding.ActivityMainBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val CHANNEL_ID = "emergency_channel"
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            startLocationUpdates()
        } else {
            Toast.makeText(this, "Permissions required for safety features", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        createNotificationChannel()
        checkAndRequestPermissions()
        setupListeners()
        setupSosSwipe()
        startPulseAnimation()
        startSwipeNudge()
    }

    override fun onResume() {
        super.onResume()
        loadUserProfile()
        binding.sosSeekBar.progress = 0
        binding.sosThumb.translationX = 0f
        startSwipeNudge()
    }

    private fun startPulseAnimation() {
        try {
            val pulseAnim = AnimationUtils.loadAnimation(this, R.anim.pulse)
            binding.pulseRing.startAnimation(pulseAnim)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun startSwipeNudge() {
        try {
            val nudgeAnim = AnimationUtils.loadAnimation(this, R.anim.nudge_horizontal)
            binding.sosThumb.startAnimation(nudgeAnim)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupSosSwipe() {
        binding.sosSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.sosThumb.clearAnimation() // Stop nudge once user starts swiping
                }
                val maxTranslation = (binding.sosSwipeContainer.width - binding.sosThumb.width - 16).coerceAtLeast(0)
                val translation = (progress.toFloat() / 100) * maxTranslation
                binding.sosThumb.translationX = translation
                binding.tvSwipeHint.alpha = 1.0f - (progress.toFloat() / 80)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (seekBar != null) {
                    if (seekBar.progress > 90) {
                        seekBar.progress = 100
                        vibrate()
                        fetchLocationAndSendSms("MEDICAL / ACCIDENT")
                        triggerEmergencyAlert("ACCIDENT / MEDICAL (SWIPE)")
                    } else {
                        seekBar.progress = 0
                        binding.sosThumb.animate().translationX(0f).setDuration(200).start()
                        binding.tvSwipeHint.animate().alpha(0.6f).setDuration(200).start()
                        startSwipeNudge() // Restart nudge if not fully swiped
                    }
                }
            }
        })
    }

    private fun loadUserProfile() {
        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val imageUriString = sharedPref.getString("profileImageUri", null)
        
        if (imageUriString != null) {
            try {
                binding.ivProfile.setImageURI(Uri.parse(imageUriString))
            } catch (e: SecurityException) {
                sharedPref.edit().remove("profileImageUri").apply()
                binding.ivProfile.setImageResource(android.R.drawable.ic_menu_view)
            } catch (e: Exception) {
                binding.ivProfile.setImageResource(android.R.drawable.ic_menu_view)
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissions.all { ActivityCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            startLocationUpdates()
        } else {
            requestPermissionLauncher.launch(permissions.toTypedArray())
        }
    }

    private fun setupListeners() {
        binding.btnTapForHelp.setOnClickListener {
            vibrate()
            fetchLocationAndSendSms("CRITICAL HELP")
            showSuccessNotification()
            Toast.makeText(this, "Emergency Response Submitted Successfully", Toast.LENGTH_SHORT).show()
        }

        binding.ivProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        binding.tvSettings.setOnClickListener {
            Toast.makeText(this, "Opening Settings...", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchLocationAndSendSms(alertType: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            sendSmsToEmergencyContact(alertType, "Location Permission Denied")
            return
        }

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    val mapsUrl = "https://www.google.com/maps/search/?api=1&query=${location.latitude},${location.longitude}"
                    sendSmsToEmergencyContact(alertType, mapsUrl)
                } else {
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            val mapsUrl = "https://www.google.com/maps/search/?api=1&query=${lastLoc.latitude},${lastLoc.longitude}"
                            sendSmsToEmergencyContact(alertType, mapsUrl)
                        } else {
                            val existingAddr = binding.tvCurrentAddress.text.toString()
                            val locMsg = if (existingAddr.contains("Fetching")) "GPS Signal weak - Location unavailable" else existingAddr
                            sendSmsToEmergencyContact(alertType, locMsg)
                        }
                    }
                }
            }
            .addOnFailureListener {
                val existingAddr = binding.tvCurrentAddress.text.toString()
                val locMsg = if (existingAddr.contains("Fetching")) "Location Error" else existingAddr
                sendSmsToEmergencyContact(alertType, locMsg)
            }
    }

    private fun sendSmsToEmergencyContact(alertType: String, locationInfo: String) {
        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val contactPhone = sharedPref.getString("contactPhone", null)
        val userName = sharedPref.getString("name", "Someone")
        val cleanLocation = locationInfo.replace("\n", " ")

        if (contactPhone.isNullOrEmpty()) {
            Toast.makeText(this, "Error: Emergency contact number is missing!", Toast.LENGTH_LONG).show()
            return
        }

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Error: SMS Permission is not granted!", Toast.LENGTH_LONG).show()
            return
        }

        try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                this.getSystemService(SmsManager::class.java)!!
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            
            val message = "$userName is in danger! Help is needed immediately (CRITICAL HELP). My Location: $cleanLocation"
            
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(contactPhone, null, parts, null, null)
            
            Toast.makeText(this, "Emergency SMS sent to relative: $contactPhone", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "SMS failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(200)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Emergency Alerts"
            val descriptionText = "High priority emergency response notifications"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun showSuccessNotification() {
        val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Response Submitted – Help is on the way")
            .setContentText("Time: $currentTime | Live location sharing active")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setAutoCancel(false)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(this).notify(1, builder.build())
        }
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                val geocoder = Geocoder(this, Locale.getDefault())
                try {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(it.latitude, it.longitude, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val address = addresses[0].getAddressLine(0)
                        binding.tvCurrentAddress.text = "$address\nLat: ${it.latitude}, Lon: ${it.longitude}"
                    }
                } catch (e: Exception) {
                    binding.tvCurrentAddress.text = "Lat: ${it.latitude}, Lon: ${it.longitude}"
                }
            }
        }
    }

    private fun triggerEmergencyAlert(type: String) {
        val intent = Intent(this, SosEvidenceActivity::class.java)
        intent.putExtra("emergency_type", type)
        startActivity(intent)
    }
}
