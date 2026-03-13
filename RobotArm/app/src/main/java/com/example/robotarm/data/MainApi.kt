package com.example.robotarm.data

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.PUT

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String,
    val surname: String
)

data class ConfirmRegistrationRequest(
    val email: String,
    val code: String
)

data class ForgotRequest(
    val email: String
)

data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val new_password: String
)

data class AuthResponse(
    val token: String?,
    val uuid: String?
)

data class ApiMessageResponse(
    val message: String? = null,
    val error: String? = null
)

data class ProfileResponse(
    val uuid: String,
    val email: String,
    val name: String,
    val surname: String
)

data class UpdateProfileRequest(
    val email: String,
    val name: String,
    val surname: String,
    val current_password: String? = null,
    val new_password: String? = null
)

data class DeleteAccountRequest(
    val current_password: String
)

interface MainApi {
    @Multipart
    @POST("/api/support/send_email")
    fun sendTicket(
        @Part("uuid") uuid: RequestBody,
        @Part("email") email: RequestBody,
        @Part("header") header: RequestBody,
        @Part("text") text: RequestBody,
        @Part image: MultipartBody.Part?
    ): Call<ApiMessageResponse>

    @POST("/api/auth/login")
    fun login(@Body request: LoginRequest): Call<AuthResponse>

    @POST("/api/auth/register/request-code")
    fun requestRegistrationCode(@Body request: RegisterRequest): Call<ApiMessageResponse>

    @POST("/api/auth/register/confirm")
    fun confirmRegistration(@Body request: ConfirmRegistrationRequest): Call<AuthResponse>

    @POST("/api/auth/forgot-password")
    fun forgotPassword(@Body request: ForgotRequest): Call<ApiMessageResponse>

    @POST("/api/auth/reset-password")
    fun resetPassword(@Body request: ResetPasswordRequest): Call<ApiMessageResponse>

    @POST("/api/auth/logout")
    fun logout(): Call<ApiMessageResponse>

    @GET("/api/user/profile")
    fun getProfile(): Call<ProfileResponse>

    @PUT("/api/user/profile")
    fun updateProfile(@Body request: UpdateProfileRequest): Call<ProfileResponse>

    @HTTP(method = "DELETE", path = "/api/user/profile", hasBody = true)
    fun deleteProfile(@Body request: DeleteAccountRequest): Call<ApiMessageResponse>
}
