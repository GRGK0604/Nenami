package com.sekusarisu.nenami.ui.screen.client

import android.content.Context
import cafe.adriel.voyager.core.model.screenModelScope
import com.sekusarisu.nenami.R
import com.sekusarisu.nenami.domain.model.ManagedClientDraft
import com.sekusarisu.nenami.domain.model.toDraft
import com.sekusarisu.nenami.domain.repository.ClientRepository
import com.sekusarisu.nenami.domain.repository.ServerRepository
import com.sekusarisu.nenami.mvi.MviViewModel
import kotlinx.coroutines.launch

class ClientEditViewModel(
        private val uuid: String,
        private val clientRepository: ClientRepository,
        serverRepository: ServerRepository,
        private val context: Context
) :
        MviViewModel<ClientEditContract.State, ClientEditContract.Event, ManagementEffect>(
                ClientEditContract.State()
        ) {

    private val management = ManagementSession(
        serverRepository, context, R.string.client_management_guest_unsupported, ::sendEffect
    ) {
        setState { copy(isLoading = false, isSaving = false, error = null) }
    }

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
            management.run(
                onError = { e ->
                    setState {
                        copy(isLoading = false, error = context.getString(R.string.client_edit_load_failed, e.message))
                    }
                }
            ) { session, _ ->
                val client = clientRepository.getClient(session, uuid)
                setState {
                    copy(isLoading = false, clientName = client.name, draft = client.toDraft(), error = null)
                }
            }
        }
    }

    private fun saveClient() {
        setState { copy(isSaving = true) }
        screenModelScope.launch {
            management.run(
                onError = { e ->
                    setState { copy(isSaving = false) }
                    sendEffect(ManagementEffect.ShowToast(context.getString(R.string.client_edit_save_failed, e.message)))
                }
            ) { session, _ ->
                clientRepository.updateClient(session, uuid, currentState.draft)
                setState { copy(isSaving = false) }
                sendEffect(ManagementEffect.ShowToast(context.getString(R.string.client_edit_saved)))
                sendEffect(ManagementEffect.NavigateBack)
            }
        }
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
