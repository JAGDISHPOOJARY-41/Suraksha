package com.example.suraksha

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RadioButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.suraksha.databinding.ActivityRegistrationBinding
import java.io.File
import java.io.FileOutputStream

class RegistrationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistrationBinding
    private var profileImageUri: Uri? = null
    private var isEditMode = false

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val internalUri = saveImageToInternalStorage(it)
            if (internalUri != null) {
                profileImageUri = internalUri
                binding.ivProfilePhoto.setImageURI(internalUri)
                binding.tvUploadHint.text = "Photo Selected"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        isEditMode = intent.getBooleanExtra("isEditMode", false)
        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        
        // Only skip to MainActivity if NOT in edit mode
        if (!isEditMode && sharedPref.getBoolean("isRegistered", false)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding = ActivityRegistrationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (isEditMode) {
            setupEditMode(sharedPref)
        }

        binding.ivProfilePhoto.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        binding.btnRegister.setOnClickListener {
            validateAndRegister()
        }
    }

    private fun setupEditMode(sharedPref: android.content.SharedPreferences) {
        binding.tvTitle.text = "Update Profile"
        binding.btnRegister.text = "Update Details"
        
        binding.etFullName.setText(sharedPref.getString("name", ""))
        binding.etPhoneNumber.setText(sharedPref.getString("phone", ""))
        binding.etAge.setText(sharedPref.getString("age", ""))
        binding.etContactName.setText(sharedPref.getString("contactName", ""))
        binding.etContactPhone.setText(sharedPref.getString("contactPhone", ""))
        
        val gender = sharedPref.getString("gender", "")
        when (gender) {
            "Female" -> binding.rbFemale.isChecked = true
            "Male" -> binding.rbMale.isChecked = true
            "Other" -> binding.rbOther.isChecked = true
        }
        
        val imageUriString = sharedPref.getString("profileImageUri", null)
        if (imageUriString != null) {
            profileImageUri = Uri.parse(imageUriString)
            binding.ivProfilePhoto.setImageURI(profileImageUri)
        }
    }

    private fun saveImageToInternalStorage(uri: Uri): Uri? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val file = File(filesDir, "profile_image.jpg")
            val outputStream = FileOutputStream(file)
            inputStream?.copyTo(outputStream)
            inputStream?.close()
            outputStream.close()
            Uri.fromFile(file)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun validateAndRegister() {
        val name = binding.etFullName.text.toString().trim()
        val phone = binding.etPhoneNumber.text.toString().trim()
        val age = binding.etAge.text.toString().trim()
        val bloodGroup = binding.spinnerBloodGroup.selectedItem.toString()
        val contactName = binding.etContactName.text.toString().trim()
        val contactPhone = binding.etContactPhone.text.toString().trim()
        
        val selectedGenderId = binding.rgGender.checkedRadioButtonId

        // Check if Profile Image is uploaded
        if (profileImageUri == null) {
            Toast.makeText(this, "Profile photo is mandatory. Please upload a photo.", Toast.LENGTH_LONG).show()
            return
        }
        
        if (name.isEmpty()) {
            binding.etFullName.error = "Name is required"
            return
        }
        if (phone.length != 10) {
            binding.etPhoneNumber.error = "Enter a valid 10-digit number"
            return
        }
        if (age.isEmpty() || age.toInt() < 1) {
            binding.etAge.error = "Enter valid age"
            return
        }
        if (selectedGenderId == -1) {
            Toast.makeText(this, "Please select gender", Toast.LENGTH_SHORT).show()
            return
        }
        if (contactName.isEmpty()) {
            binding.etContactName.error = "Emergency contact name required"
            return
        }
        if (contactPhone.length != 10) {
            binding.etContactPhone.error = "Enter a valid 10-digit number"
            return
        }

        val gender = findViewById<RadioButton>(selectedGenderId).text.toString()

        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putBoolean("isRegistered", true)
            putString("name", name)
            putString("phone", phone)
            putString("age", age)
            putString("bloodGroup", bloodGroup)
            putString("gender", gender)
            putString("contactName", contactName)
            putString("contactPhone", contactPhone)
            putString("profileImageUri", profileImageUri?.toString())
            apply()
        }

        Toast.makeText(this, if (isEditMode) "Profile Updated" else "Registration Successful", Toast.LENGTH_SHORT).show()
        
        if (isEditMode) {
            finish() // Go back to ProfileActivity
        } else {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }
}