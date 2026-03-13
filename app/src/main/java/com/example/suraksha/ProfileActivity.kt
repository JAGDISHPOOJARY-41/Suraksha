package com.example.suraksha

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.suraksha.databinding.ActivityProfileBinding
import java.util.Calendar

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        loadUserData()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnEdit.setOnClickListener {
            val intent = Intent(this, RegistrationActivity::class.java)
            intent.putExtra("isEditMode", true)
            startActivity(intent)
        }

        binding.btnHome.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        binding.btnCallRelative.setOnClickListener {
            val phone = binding.tvRelativeName.tag as? String
            if (!phone.isNullOrEmpty()) {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                startActivity(intent)
            }
        }

        binding.btnLogout.setOnClickListener {
            logoutAccount()
        }
    }

    private fun logoutAccount() {
        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            clear()
            apply()
        }

        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()

        // Redirect to RegistrationActivity and clear activity stack
        val intent = Intent(this, RegistrationActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun loadUserData() {
        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        
        val name = sharedPref.getString("name", "N/A")
        val phone = sharedPref.getString("phone", "N/A")
        val age = sharedPref.getString("age", "N/A")
        val bloodGroup = sharedPref.getString("bloodGroup", "N/A")
        val contactName = sharedPref.getString("contactName", "N/A")
        val contactPhone = sharedPref.getString("contactPhone", "")
        val imageUriString = sharedPref.getString("profileImageUri", null)
        
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        // Header
        binding.tvUserNameLarge.text = name
        binding.tvMemberSince.text = "Member since $currentYear"
        
        if (imageUriString != null) {
            try {
                binding.ivProfileLarge.setImageURI(Uri.parse(imageUriString))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Details using the included item layouts
        binding.itemFullName.tvDetailLabel.text = "Full Name"
        binding.itemFullName.tvDetailValue.text = name
        binding.itemFullName.ivDetailIcon.setImageResource(android.R.drawable.ic_menu_myplaces)

        binding.itemBloodGroup.tvDetailLabel.text = "Blood Group"
        binding.itemBloodGroup.tvDetailValue.text = bloodGroup
        binding.itemBloodGroup.ivDetailIcon.setImageResource(android.R.drawable.ic_menu_info_details)

        binding.itemPhone.tvDetailLabel.text = "Phone Number"
        binding.itemPhone.tvDetailValue.text = phone
        binding.itemPhone.ivDetailIcon.setImageResource(android.R.drawable.ic_menu_call)

        binding.itemAge.tvDetailLabel.text = "Age"
        binding.itemAge.tvDetailValue.text = age
        binding.itemAge.ivDetailIcon.setImageResource(android.R.drawable.ic_menu_today)

        // Emergency Relative
        binding.tvRelativeName.text = contactName
        binding.tvRelativeName.tag = contactPhone
        binding.tvRelationship.text = "Primary Contact"
    }

    override fun onResume() {
        super.onResume()
        loadUserData() // Refresh data if it was updated in RegistrationActivity
    }
}
