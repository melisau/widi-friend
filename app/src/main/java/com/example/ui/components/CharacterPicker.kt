package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AvatarStyle
import com.example.model.PetSpecies
import com.example.model.ReadyCharacter

private enum class CharacterKind(@StringRes val labelRes: Int, val characters: List<ReadyCharacter>) {
    WOMEN(R.string.character_women, ReadyCharacter.women),
    MEN(R.string.character_men, ReadyCharacter.men),
    ANIMALS(R.string.character_animals, ReadyCharacter.animals);

    companion object {
        fun of(species: PetSpecies) = when (species) {
            PetSpecies.GIRL -> WOMEN
            PetSpecies.BOY -> MEN
            else -> ANIMALS
        }
    }
}

/**
 * The ready characters: women, men or animals. A [saved] character that somebody made themselves
 * comes first, so that trying the others does not lose it. Another kind brings a character of that
 * kind at once, so that everything else on the screen is about the same person: the one that was
 * left there, or the first.
 */
@Composable
fun CharacterPicker(
    species: PetSpecies,
    style: AvatarStyle,
    saved: ReadyCharacter?,
    onChoose: (ReadyCharacter) -> Unit,
    tagPrefix: String
) {
    val kind = CharacterKind.of(species)
    // Species, name and look of who was left in each kind
    var left by rememberSaveable { mutableStateOf(HashMap<CharacterKind, Triple<PetSpecies, String, String>>()) }
    var name by rememberSaveable { mutableStateOf(saved?.name ?: species.defaultName) }
    val ownLabel = stringResource(R.string.character_mine)
    fun isShown(character: ReadyCharacter) =
        character.species == species && (!species.isHuman || character.style == style)

    fun choose(character: ReadyCharacter) {
        name = character.name
        onChoose(character)
    }

    fun show(other: CharacterKind) {
        if (other == kind) return
        val there = left[other]?.let { (species, name, look) -> ReadyCharacter(species, name, AvatarStyle.decode(look, species)) }
            ?: saved?.takeIf { CharacterKind.of(it.species) == other }
            ?: other.characters.first()
        left = HashMap(left).apply { put(kind, Triple(species, name, style.encode())) }
        choose(there)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillRow {
            CharacterKind.entries.forEach { entry ->
                ChoicePill(
                    label = stringResource(entry.labelRes),
                    selected = kind == entry,
                    onClick = { show(entry) },
                    testTag = "${tagPrefix}kind_${entry.name.lowercase()}"
                )
            }
        }
        val own = saved?.takeIf { mine ->
            mine.species.isHuman && CharacterKind.of(mine.species) == kind && kind.characters.none { it.style == mine.style }
        }
        // Each kind starts at its own chosen character
        key(kind) {
            val chosen = kind.characters.indexOfFirst(::isShown)
            LazyRow(
                state = rememberLazyListState(initialFirstVisibleItemIndex = (chosen - 1).coerceAtLeast(0)),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}list")
            ) {
                if (own != null) item {
                    AvatarChoice(
                        label = ownLabel, species = own.species, avatarStyle = own.style, selected = isShown(own),
                        onClick = { choose(own) }, testTag = "${tagPrefix}mine", focus = LookFocus.HEAD
                    )
                }
                items(kind.characters, key = { it.key }) { character ->
                    AvatarChoice(
                        label = character.name,
                        species = character.species,
                        avatarStyle = character.style,
                        selected = isShown(character),
                        onClick = { choose(character) },
                        testTag = "$tagPrefix${character.key}",
                        description = "${character.name}, " + stringResource(
                            when (character.species) {
                                PetSpecies.GIRL -> R.string.settings_woman
                                PetSpecies.BOY -> R.string.settings_man
                                else -> character.species.taglineRes
                            }
                        ),
                        focus = LookFocus.HEAD
                    )
                }
            }
        }
    }
}
