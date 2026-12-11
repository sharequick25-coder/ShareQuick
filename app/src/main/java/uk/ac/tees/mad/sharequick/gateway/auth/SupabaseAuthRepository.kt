package uk.ac.tees.mad.sharequick.gateway.auth

import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.gotrue.user.UserInfo
import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import uk.ac.tees.mad.sharequick.hub.entity.SqUser
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

class SupabaseAuthRepository : AuthPort {

    val supabase: SupabaseClient = createSupabaseClient(
        supabaseUrl = "https://gbdfvzbpcstyzrucqyul.supabase.co",
        supabaseKey = "sb_publishable_k2LXn0VhncBeQNuZxduuIQ_b0Fk-11D"
    ) {
        install(Auth) {
            alwaysAutoRefresh = true
            autoSaveToStorage = true
        }
        install(Postgrest)
    }

    private val auth get() = supabase.auth

    override suspend fun signIn(email: String, password: String): Result<SqUser> {
        return try {
            auth.signInWith(Email) {
                this.email = email
                this.password = password
            }

            val user = auth.currentUserOrNull()
                ?: return Result.failure(Exception("Failed to get current user after sign in"))

            Result.success(user.toSqUser())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        displayName: String
    ): Result<SqUser> {
        return try {
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
                data = kotlinx.serialization.json.buildJsonObject {
                    put("display_name", kotlinx.serialization.json.JsonPrimitive(displayName))
                }
            }

            val user = auth.currentUserOrNull()

            if (user != null) {
                Result.success(user.toSqUser())
            } else {
                Result.failure(Exception("Registration successful. Please check your email to confirm your account."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signOut(): Result<Unit> {
        return try {
            auth.signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun sessionFlow(): Flow<SqUser?> {
        return auth.sessionStatus.map { status ->
            when (status) {
                is SessionStatus.Authenticated -> {
                    status.session.user?.toSqUser()   // ← Safe call added
                }
                else -> null
            }
        }
    }

    override suspend fun currentUser(): SqUser? {
        return try {
            val session = auth.currentSessionOrNull() ?: return null
            Log.d("Sesssion", session.user?.toSqUser().toString())
            session.user?.toSqUser()
        } catch (e: Exception) {
            null
        }
    }

    private fun UserInfo.toSqUser(): SqUser {
        val displayName = userMetadata?.get("display_name")?.jsonPrimitive?.contentOrNull
            ?: email?.substringBefore("@")
            ?: "User"

        return SqUser(
            id = id,
            email = email.orEmpty(),
            displayName = displayName
        )
    }
}