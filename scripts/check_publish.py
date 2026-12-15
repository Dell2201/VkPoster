from pathlib import Path
src=(Path(__file__).resolve().parents[1]/'app/src/main/java/ru/sk48/poster/ui/ComposerScreen.kt').read_text(encoding='utf8')
pre, post=src.split('onClick = { confirmVisible = true }',1)
button=post.split('Icons.Default.Send',1)[0]
assert '.height(' not in button and '.heightIn(min =' in button, 'Fixed height clips wrapped text'
assert 'state.community?.displayName' in pre[-420:]
assert 'state.community != null && state.message.isNotBlank()' in button
assert 'Text("Опубликовать")' in post[:850]
print('Publish button layout source checks OK')
