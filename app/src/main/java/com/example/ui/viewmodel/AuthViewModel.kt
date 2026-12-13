package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ImgBBUploader
import com.example.data.repository.AuthRepository
import com.example.data.repository.ProfileLoadState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val imgBBUploader: ImgBBUploader,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<ProfileLoadState> = authRepository.observeUserProfile(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProfileLoadState.Loading
        )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isEmailVerified = MutableStateFlow(
        Firebase.auth.currentUser?.isEmailVerified == true
    )
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified.asStateFlow()

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun completeRegistration(
        context: Context,
        name: String,
        phone: String,
        selectedPhotoUri: Uri?,
        googleFallbackPhotoUrl: String?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            var finalPhotoUrl = googleFallbackPhotoUrl
            if (selectedPhotoUri != null) {
                val uploadRes = imgBBUploader.uploadImage(context, selectedPhotoUri)
                if (uploadRes.isFailure) {
                    _isSubmitting.value = false
                    _statusMessage.value = uploadRes.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                finalPhotoUrl = uploadRes.getOrNull()
            }
            val result = authRepository.completeRegistration(name, phone, finalPhotoUrl)
            _isSubmitting.value = false
            if (result.isFailure) {
                _statusMessage.value = result.exceptionOrNull()?.localizedMessage ?: "নিবন্ধন ব্যর্থ হয়েছে"
            }
        }
    }

    fun updateProfile(
        context: Context,
        name: String,
        phone: String,
        selectedPhotoUri: Uri?,
        currentPhotoUrl: String?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            var finalPhotoUrl = currentPhotoUrl
            if (selectedPhotoUri != null) {
                val uploadRes = imgBBUploader.uploadImage(context, selectedPhotoUri)
                if (uploadRes.isFailure) {
                    _isSubmitting.value = false
                    _statusMessage.value = uploadRes.exceptionOrNull()?.message ?: "ছবি আপলোড ব্যর্থ"
                    return@launch
                }
                finalPhotoUrl = uploadRes.getOrNull()
            }
            val result = authRepository.updateOwnProfile(name, phone, finalPhotoUrl)
            _isSubmitting.value = false
            _statusMessage.value = if (result.isSuccess) {
                "প্রোফাইল সফলভাবে হালনাগাদ হয়েছে"
            } else {
                result.exceptionOrNull()?.localizedMessage ?: "প্রোফাইল আপডেট ব্যর্থ"
            }
        }
    }

    fun sendVerificationEmail() {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = authRepository.sendEmailVerification()
            _isSubmitting.value = false
            _statusMessage.value = if (res.isSuccess) {
                "ভেরিফিকেশন লিংক আপনার ইমেইলে পাঠানো হয়েছে।"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "ইমেইল পাঠানো যায়নি"
            }
        }
    }

    fun refreshEmailVerification() {
        viewModelScope.launch {
            _isSubmitting.value = true
            val res = authRepository.refreshEmailVerification()
            _isSubmitting.value = false
            if (res.isSuccess) {
                _isEmailVerified.value = res.getOrDefault(false)
            }
            _statusMessage.value = when {
                res.isFailure -> res.exceptionOrNull()?.localizedMessage ?: "অবস্থা যাচাই ব্যর্থ"
                res.getOrDefault(false) -> "ইমেইল সফলভাবে ভেরিফাই হয়েছে।"
                else -> "ইমেইল এখনও ভেরিফাই হয়নি। ইনবক্স বা স্প্যাম ফোল্ডার দেখুন।"
            }
        }
    }
}
