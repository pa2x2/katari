package app.katari.sync.client.kind.devicechoice

import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.enumsNamed
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.records.devicechoice.PublishedChoices

internal fun PublishedChoices.choiceSet(): ChoiceSet = ChoiceSet(
    dataOff = dataOff.enumsNamed(DataGroup.entries),
    areasOff = areasOff.enumsNamed(SettingsArea.entries),
    settingsOff = settingsOff.toSet(),
    menusOff = menusOff.enumsNamed(MenuSettings.entries),
    settingsOn = settingsOn.toSet(),
    dataOn = dataOn.enumsNamed(DataGroup.entries),
)

internal fun ChoiceSet.published() = PublishedChoices(
    dataOff = dataOff.map { it.name }.sorted(),
    areasOff = areasOff.map { it.name }.sorted(),
    settingsOff = settingsOff.sorted(),
    menusOff = menusOff.map { it.name }.sorted(),
    settingsOn = settingsOn.sorted(),
    dataOn = dataOn.map { it.name }.sorted(),
)
