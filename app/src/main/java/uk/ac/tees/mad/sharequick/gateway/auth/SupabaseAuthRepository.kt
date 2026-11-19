package uk.ac.tees.mad.sharequick.gateway.auth

import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.gotrue.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uk.ac.tees.mad.sharequick.hub.entity.SqUser
import uk.ac.tees.mad.sharequick.hub.port.AuthPort

class SupabaseAuthRepository : AuthPort {
    override suspend fun signIn(
        email: String,
        password: String
    ): Result<SqUser> {
        TODO("Not yet implemented")
    }

    override suspend fun register(
        email: String,
        password: String,
        displayName: String
    ): Result<SqUser> {
        TODO("Not yet implemented")
    }

    override suspend fun signOut(): Result<Unit> {
        TODO("Not yet implemented")
    }

    override fun sessionFlow(): Flow<SqUser?> {
        TODO("Not yet implemented")
    }

    override suspend fun currentUser(): SqUser? {
        TODO("Not yet implemented")
    }


}