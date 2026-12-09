package com.hritik.parkingalert

data class AppUser(
    val uid: String = "",
    val username: String = "",
    val phone: String = "",
    val email: String = "",
    val vehiclePlate: String = "",
    val profilePhotoUri: String? = null,
    val isAdmin: Boolean = false,
    val status: String = "active" // active, suspended, blocked
)
