package com.fitnessapp.ui.programs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramTemplate
import com.fitnessapp.core.domain.repository.ProgramRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProgramsViewModel @Inject constructor(
    private val programRepository: ProgramRepository,
) : ViewModel() {

    /** null while loading. */
    val programs: StateFlow<List<Program>?> = programRepository.observePrograms()
        .map<List<Program>, List<Program>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val templates: List<ProgramTemplate> = programRepository.templates

    fun createFromTemplate(template: ProgramTemplate, onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(programRepository.createFromTemplate(template.id)) }
    }

    fun createBlank(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(programRepository.createProgram(name)) }
    }

    fun setActive(program: Program, active: Boolean) {
        viewModelScope.launch { programRepository.setActive(program.id, active) }
    }
}
