from pathlib import Path
screen=(Path(__file__).resolve().parents[1]/'app/src/main/java/ru/sk48/poster/ui/SettingsScreen.kt').read_text(encoding='utf8')
assert 'ExposedDropdownMenuBox(' in screen and 'RadioButton' not in screen
assert 'readOnly = true' in screen and 'Effort.entries.forEach' in screen
assert 'vm.setEffort(option)' in screen and 'onDismissRequest = { effortOpen = false }' in screen
print('Effort menu source checks OK')
