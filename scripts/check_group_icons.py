from pathlib import Path
src=(Path(__file__).resolve().parents[1]/'app/src/main/java/ru/sk48/poster/ui/GroupSettings.kt').read_text(encoding='utf8')
row=src.split('s.communities.forEach')[1].split('OutlinedButton')[0]
assert row.count('IconButton(')==2 and 'TextButton(' not in row
assert 'Icons.Default.Edit' in row and 'Icons.Default.Close' in row and row.count('contentDescription')==2
assert 'vm.editGroup(g)' in row and 'deleting = g' in row and 'saveGroup' not in row
assert 'confirmButton=' in src and 'vm.saveGroup(group,true)' in src
print('Group action icons and deletion confirmation: source checks OK')
