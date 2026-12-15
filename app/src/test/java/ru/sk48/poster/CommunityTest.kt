package ru.sk48.poster
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import ru.sk48.poster.ai.DeepSeek

internal val COMMUNITIES = listOf(
    Community(1,"Тест А","+10000000001","a.example.org","","",""),
    Community(2,"Тест Б","+10000000002","b.example.org","","","")
)
class CommunityTest {
    @Test fun validateId() {
        assertEquals(123L, Groups.parse("123"))
        listOf("0","-123","001","123a"," 123","123 ","99999999999999999999999999").forEach { assertNull(Groups.parse(it)) }
    }
    @Test fun localGroups() {
        val group = Community(123,"Тест", "12345","example.org","Москва","#тест","Сервис")
        val all = Groups.decode(Groups.encode(COMMUNITIES + group + group))
        assertEquals(COMMUNITIES + group,all)
        assertEquals(COMMUNITIES,Groups.decode(Groups.encode(all.dropLast(1))))
        assertTrue(Groups.decode("bad").isEmpty())
    }
    @Test fun removeAnyIncludingLast() {
        val one = COMMUNITIES.drop(1)
        assertEquals(one,Groups.decode(Groups.encode(one)))
        assertTrue(Groups.decode(Groups.encode(emptyList())).isEmpty())
    }
    @Test fun cleanInstallAndUpgrade() {
        val fresh = Groups.initial(false,null,null)
        assertTrue(fresh.first.isEmpty())
        assertEquals("",fresh.second)
        val old = Groups.initial(true,Groups.encode(COMMUNITIES),null)
        assertEquals(COMMUNITIES,old.first)
        assertEquals("",old.second)
        assertEquals("12345",Groups.initial(true,null,"12345").second)
        assertEquals(fresh,Groups.initial(false,"[]",""))
    }
    @Test fun groupLookup() {
        val ok = JSONObject("""{"response":{"groups":[{"id":123,"name":"Тест","is_admin":1}]}}""")
        assertEquals("Тест",Groups.managedName(ok,123))
        assertNull(Groups.managedName(ok,124))
        assertNull(Groups.managedName(JSONObject("""{"response":[{"id":123,"name":"Тест","is_admin":0}]}"""),123))
    }
    @Test fun separateContacts() {
        val group = Community(123,"Группа", "","","","","")
        val text = DeepSeek.systemPrompt(group, "Кратко")
        assertTrue(text.contains("Группа"))
        assertFalse(text.contains("Москва") || text.contains("📞") || text.contains("a.example.org"))
        assertTrue(DeepSeek.systemPrompt(group.copy(phone="12345"),"Кратко").contains("📞 12345"))
    }
}