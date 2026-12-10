package uk.ac.tees.mad.sharequick.gateway.auth

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.SupabaseClientBuilder
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.gotrue.user.UserInfo
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.websocket.WebSocketDeflateExtension.Companion.install
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uk.ac.tees.mad.sharequick.hub.entity.SqUser
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

class SupabaseAuthRepository : AuthPort {

    val supabase = createSupabaseClient(
            supabaseUrl = "https://gbdfvzbpcstyzrucqyul.supabase.co",
            supabaseKey = "sb_publishable_k2LXn0VhncBeQNuZxduuIQ_b0Fk-11D"
          ) {
            install(Auth){
                alwaysAutoRefresh = false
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
                ?: return Result.failure(Exception("Sign in failed"))
            Result.success(user.toSqUser())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(email: String, password: String, displayName: String): Result<SqUser> {
        return try {
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
                data = kotlinx.serialization.json.buildJsonObject {
                    put("display_name", kotlinx.serialization.json.JsonPrimitive(displayName))
                }
            }
            val user = auth.currentUserOrNull()
                ?: return Result.failure(Exception("Registration failed"))
            Result.success(user.toSqUser())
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
            auth.currentUserOrNull()?.toSqUser()
        }
    }

    override suspend fun currentUser(): SqUser? {
        return try {
            auth.currentUserOrNull()?.toSqUser()
        } catch (e: Exception) {
            null
        }
    }

    private fun UserInfo.toSqUser(): SqUser {
        val name = userMetadata?.get("display_name")?.toString()?.trim('"') ?: email ?: id
        return SqUser(id = id, email = email ?: "", displayName = name)
    }
}