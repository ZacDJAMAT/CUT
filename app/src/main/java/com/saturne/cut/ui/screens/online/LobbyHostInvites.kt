package com.saturne.cut.ui.screens.online

import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.toSocialError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Pause entre deux invitations, en millisecondes : celle des règles, comptée depuis la confirmation de l'envoi. */
private val INVITE_COOLDOWN_MS = TimeUnit.SECONDS.toMillis(FriendCodeRules.INVITE_COOLDOWN_S.toLong())

/**
 * Invitations envoyées par l'hôte pendant l'attente de son invité : amis invitables, envoi, refus vu, retrait à la
 * fermeture du salon. Le ViewModel du salon reste seul détenteur de son état : [state] le lit, [onState] le modifie.
 * Après un envoi, « Inviter » reste désactivé [FriendCodeRules.INVITE_COOLDOWN_S] secondes (anti-spam des règles).
 */
internal class LobbyHostInvites(
    private val scope: CoroutineScope,
    private val invitations: LobbyInvitations,
    private val state: () -> OnlineLobbyUiState,
    private val onState: ((OnlineLobbyUiState) -> OnlineLobbyUiState) -> Unit,
    private val timeoutMs: Long,
) {
    private var friendList: List<Friend> = emptyList()

    /** Amis invités dans le salon en cours, avec l'écoute de leur invitation (null pendant l'envoi). */
    private val invited = mutableMapOf<String, Job?>()

    /** Fin de la pause anti-spam en cours. */
    private var cooldown: Job? = null

    /** Amis du compte, tels que lus par le salon. */
    fun onFriends(friends: List<Friend>) {
        friendList = friends
        publishFriends()
    }

    /** Invite l'ami [uid] dans le salon en attente ; son refus (invitation retirée) sera signalé. [myName] : pseudo de l'hôte. */
    fun invite(uid: String, myName: String?) {
        val current = state()
        val code = (current.step as? LobbyStep.Hosting)?.code ?: return
        val friend = friendList.firstOrNull { it.uid == uid } ?: return
        val name = myName ?: return
        if (uid in invited || current.inviteCooldown) return
        invited[uid] = null
        cooldown?.cancel()
        onState { it.copy(inviteCooldown = true) }
        publishFriends()
        scope.launch {
            val result = invitations.send(uid, code, name)
            val stillHosting = state().step == LobbyStep.Hosting(code) && uid in invited
            result.fold(
                onSuccess = {
                    // Salon fermé pendant l'envoi : l'invitation ne sert plus
                    if (!stillHosting) return@fold invitations.withdraw(listOf(uid))
                    invited[uid] = watchSent(friend, code)
                    startCooldown()
                    onState { it.copy(inviteNotice = InviteNotice.Sent(friend.name)) }
                },
                onFailure = { error ->
                    if (!stillHosting) return@fold
                    invited.remove(uid)
                    publishFriends()
                    onState { it.copy(inviteNotice = InviteNotice.Failed(error.toSocialError()), inviteCooldown = false) }
                },
            )
        }
    }

    /**
     * Le salon de l'hôte se ferme (annulé, expiré, lancé) : ses invitations envoyées sont retirées au mieux, en une fois
     * bornée, hors de la tâche en cours. Sans invitation envoyée, l'état ne change pas.
     */
    fun end() {
        val sentTo = invited.keys.toList()
        invited.values.forEach { it?.cancel() }
        invited.clear()
        cooldown?.cancel()
        cooldown = null
        if (state().inviteCooldown) onState { it.copy(inviteCooldown = false) }
        if (sentTo.isEmpty()) return
        publishFriends()
        scope.launch { withTimeoutOrNull(timeoutMs) { invitations.withdraw(sentTo) } }
    }

    private fun startCooldown() {
        cooldown?.cancel()
        cooldown = scope.launch {
            delay(INVITE_COOLDOWN_MS)
            onState { it.copy(inviteCooldown = false) }
        }
    }

    private fun publishFriends() = onState { current ->
        current.copy(friends = friendList.map { InvitableFriend(it.uid, it.name, sent = it.uid in invited) })
    }

    /**
     * L'invitation à [friend] a été vue vivante puis a disparu alors que le salon attend toujours : l'ami a refusé. Le
     * salon reste ouvert et le code partageable ; l'ami peut être réinvité. Écoute en échec : l'ami redevient invitable,
     * sans message.
     */
    private fun watchSent(friend: Friend, code: String): Job = scope.launch {
        val declined = invitations.sent(friend.uid).catch { }.dropWhile { !it }.firstOrNull { !it } != null
        if (state().step != LobbyStep.Hosting(code)) return@launch
        invited.remove(friend.uid)
        publishFriends()
        if (declined) onState { it.copy(inviteNotice = InviteNotice.Declined(friend.name)) }
    }
}
