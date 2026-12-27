package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.AuthType
import com.sekusarisu.nenami.domain.model.ManagedClientDraft
import com.sekusarisu.nenami.domain.model.ServerInstance
import com.sekusarisu.nenami.domain.model.toDraft
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import com.sekusarisu.nenami.ui.screen.isSessionAuthError
import kotlinx.coroutines.launch

class ClientEditViewModel(
        private val uuid: String,
        private val clientRepository: ClientRepository,
        private val serverRepository: ServerRepository,
        private val context: Context
) :
        MviViewModel<ClientEditContract.State, ClientEditContract.Event, ClientEditContract.Effect>(
                ClientEditContract.State()
        ) {

    init {
        loadClient()
    }

    override fun onEvent(event: ClientEditContract.Event) {
        when (event) {
            is ClientEditContract.Event.TextChanged -> {
                setState {
                    copy(
                            draft =
                                    draft.updateTextField(
                                            field = event.field,
                                            value = event.value
                                    )
                    )
                }
            }
            is ClientEditContract.Event.HiddenChanged -> {
                setState { copy(draft = draft.copy(hidden = event.value)) }
            }
            is ClientEditContract.Event.Save -> saveClient()
            is ClientEditContract.Event.Retry -> loadClient()
        }
    }

    private fun loadClient() {
        setState { copy(isLoading = true, error = null) }
        screenModelScope.launch {
            var activeServerId: Long? = null
            var activeAuthType = AuthType.PASSWORD
            try {
                val server =
                        serverRepository.getActive()
                                ?: throw Exception(
                                        context.getString(R.string.error_no_server_selected)
                                )
                activeServerId = server.id
                activeAuthType = server.authType
                ensureAdminAccess(server)
                val session = serverRepository.ensureSession(server)
                val client =
                        clientRepository.getClient(
                                session = session,
                                uuid = uuid
                        )
                setState {
                    copy(
                            isLoading = false,
                            clientName = client.name,
                            draft = client.toDraft(),
                            error = null
                    )
                }
            } catch (e: Exception) {
                if (activeServerId != null &&
                                handleSessionExpired(
                                        activeServerId,
                                        e,
                                        activeAuthType
                                )
                ) {
                    return@launch
                }
                setState {
                    copy(
                            isLoading = false,
                            error = context.getString(R.string.client_edit_load_failed, e.message)
                    )
                }
            }
        }
    }

    private fun saveClient() {
        setState { copy(isSaving = true) }
        screenModelScope.launch {
            var activeServerId: Long? = null
            var activeAuthType = AuthType.PASSWORD
            try {
                val server =
                        serverRepository.getActive()
                                ?: throw Exception(
                                        context.getString(R.string.error_no_server_selected)
                                )
                activeServerId = server.id
                activeAuthType = server.authType
                ensureAdminAccess(server)
                val session = serverRepository.ensureSession(server)
                clientRepository.updateClient(
                        session = session,
                        uuid = uuid,
                        draft = currentState.draft
                )
                setState { copy(isSaving = false) }
                sendEffect(
                        ClientEditContract.Effect.ShowToast(
                                context.getString(R.string.client_edit_saved)
                        )
                )
                sendEffect(ClientEditContract.Effect.NavigateBack)
            } catch (e: Exception) {
                if (activeServerId != null &&
                                handleSessionExpired(
                                        activeServerId,
                                        e,
                                        activeAuthType
                                )
                ) {
                    return@launch
                }
                setState { copy(isSaving = false) }
                sendEffect(
                        ClientEditContract.Effect.ShowToast(
                                context.getString(R.string.client_edit_save_failed, e.message)
                        )
                )
            }
        }
    }

    private fun ensureAdminAccess(server: ServerInstance) {
        if (server.authType == AuthType.GUEST) {
            throw IllegalStateException(context.getString(R.string.client_management_guest_unsupported))
        }
    }

    private fun handleSessionExpired(
            serverId: Long,
            error: Throwable,
            authType: AuthType
    ): Boolean {
        if (!error.isSessionAuthError()) return false
        if (authType == AuthType.GUEST) return false
        setState { copy(isLoading = false, isSaving = false, error = null) }
        sendEffect(
                ClientEditContract.Effect.ShowToast(
                        error.message ?: context.getString(R.string.error_no_session)
                )
        )
        if (authType == AuthType.PAT) {
            sendEffect(ClientEditContract.Effect.NavigateToServerEdit(serverId))
        } else {
            sendEffect(
                    ClientEditContract.Effect.NavigateToServerRelogin(
                            serverId = serverId,
                    )
            )
        }
        return true
    }
}

private fun ManagedClientDraft.updateTextField(
        field: ClientEditContract.TextField,
        value: String
): ManagedClientDraft =
        when (field) {
            ClientEditContract.TextField.NAME -> copy(name = value)
            ClientEditContract.TextField.REMARK -> copy(remark = value)
            ClientEditContract.TextField.PUBLIC_REMARK -> copy(publicRemark = value)
            ClientEditContract.TextField.WEIGHT -> copy(weight = value)
        }
