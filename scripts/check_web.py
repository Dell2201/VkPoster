from pathlib import Path
from xml.etree import ElementTree as ET
root = Path(__file__).resolve().parents[1]
src = root / 'app/src/main/java/ru/sk48/poster'
def read(name): return (src / name).read_text(encoding='utf8')
a = read('vk/VkAuth.kt')
v = read('vm/PostViewModel.kt')
w = read('ui/VkLoginDialog.kt')
assert 'const val REDIRECT = "https://oauth.vk.com/blank.html"' in a, 'Web redirect missing'
assert '"redirect_uri", REDIRECT)' in a and 'redirectUri = VkAuth.REDIRECT' in v
assert 'DEFAULT_CLIENT_ID' not in a+v+read('ui/SettingsScreen.kt') and '"wall photos groups"' in a and '"S256"' in a
assert 'redirect.state != pkce.state' in v and 'VkAuth.isCallback(Uri.parse(value))' in v and 'com.android.chrome' in v
assert 'WebView' not in w and 'vm.openChrome(context)' in w
assert 'state.price.isNotBlank()' not in read('ui/ComposerScreen.kt') and 'if (topic.isEmpty() && draft.photos.isEmpty())' in v
assert 'encodedAuthority == target.encodedAuthority' in a and 'encodedPath == target.encodedPath' in a
assert '://vk.ru/blank.html' not in a+w+read('ui/SettingsScreen.kt')
for xml in (root/'app/src/main').rglob('*.xml'): ET.parse(xml)
assert 'android:scheme="vk' not in (root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf8')
print('Web OAuth source checks and XML parsing OK')