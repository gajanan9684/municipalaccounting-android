package org.municipalaccounting.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val modules = listOf("Overview","Account heads","Funds & schemes","Budget","Grants","Form 64 payments","Journals","Bank & cash","Registers","Reports","Backup & restore")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); val ledger=Ledger(this); setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { App(ledger) } } } }
}

@Composable fun App(ledger:Ledger) {
    var page by remember { mutableStateOf("Overview") }; var revision by remember { mutableIntStateOf(0) }; var message by remember { mutableStateOf("") }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(190.dp).fillMaxHeight().padding(8.dp).verticalScroll(rememberScrollState())) {
            Text("Municipalaccounting", style=MaterialTheme.typography.titleLarge); Text("Accountant Edition", style=MaterialTheme.typography.labelMedium); Spacer(Modifier.height(12.dp))
            modules.forEach { name -> TextButton(onClick={page=name;message=""}, modifier=Modifier.fillMaxWidth()) { Text(name) } }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(page, style=MaterialTheme.typography.headlineSmall); if(message.isNotBlank()) Text(message, color=MaterialTheme.colorScheme.primary)
            key(page,revision) { when(page) {
                "Overview" -> Overview(ledger)
                "Account heads" -> Heads(ledger,{revision++},{message=it})
                "Journals" -> Journal(ledger,{revision++},{message=it})
                "Reports" -> Reports(ledger)
                "Backup & restore" -> Backup(ledger,{message=it})
                else -> GenericModule(page,ledger,{revision++},{message=it})
            } }
        }
    }
}

@Composable fun Overview(ledger:Ledger) { Text("Offline financial management for urban local bodies."); Text("${ledger.heads().size} heads · ${ledger.journal().size} journals"); Text("Workflow: setup → budget → grant receipt → Form 64 payment → journal → reports."); Text("Money is stored exactly in paise. Every journal is balanced and linked to debit and credit account heads.") }

@Composable fun Heads(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var fn by remember{mutableStateOf("")};var obj by remember{mutableStateOf("")};var name by remember{mutableStateOf("")}
    Field("Function code (3 digits)",fn){fn=it}; Field("Object code (4 digits)",obj){obj=it}; Field("Account head name",name){name=it}; Text("Generated account code: $fn$obj")
    Button(onClick={runCatching{ledger.addHead(fn,obj,name)}.onSuccess{refresh();fail("Account head saved")}.onFailure{fail(it.message?:"Cannot save")}}){Text("Add account head")}; Text("Classification: object first digit 1 receipt, 2 expenditure, 3 liability, 4 asset")
    ledger.heads().forEach{Text("${it.first} · ${it.second}")}
}

@Composable fun Journal(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var date by remember{mutableStateOf(java.time.LocalDate.now().toString())};var note by remember{mutableStateOf("")};var dr by remember{mutableStateOf("")};var cr by remember{mutableStateOf("")};var amt by remember{mutableStateOf("")}
    Field("Journal date YYYY-MM-DD",date){date=it};Field("Narration",note){note=it};HeadPicker("Debit head",ledger.heads(),dr){dr=it};HeadPicker("Credit head",ledger.heads(),cr){cr=it};Field("Amount ₹",amt){amt=it}
    Button(onClick={runCatching{ledger.post(date,note,dr,cr,amt)}.onSuccess{refresh();fail("Balanced journal posted")}.onFailure{fail(it.message?:"Cannot post")}}){Text("Post balanced journal")}; ledger.journal().forEach{HorizontalDivider();Text(it)}
}

@Composable fun GenericModule(page:String,ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    val kind=page; var date by remember{mutableStateOf(java.time.LocalDate.now().toString())};var title by remember{mutableStateOf("")};var detail by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var scheme by remember{mutableStateOf("")}
    Text(when(page){"Budget"->"Create or import budget allocations by function and object code.";"Grants"->"Record sanctioned and received grants; receipts cannot exceed sanction.";"Form 64 payments"->"Record scheme-linked payment vouchers and deductions.";"Bank & cash"->"Maintain bank accounts, cheque series and cash book.";"Funds & schemes"->"Set up council funds and grant schemes.";"Registers"->"View grant, voucher, journal and bank registers.";else->"Record and review $page."})
    Field("Date YYYY-MM-DD",date){date=it};Field("Reference / name",title){title=it};Field("Details / authority / voucher",detail){detail=it};Field("Amount ₹ (optional)",amount){amount=it};Field("Scheme (required for grant and Form 64)",scheme){scheme=it}
    Button(onClick={runCatching{ledger.addEntry(kind,date,title,detail,amount,scheme)}.onSuccess{refresh();fail("$page entry saved")}.onFailure{fail(it.message?:"Cannot save")}}){Text("Save $page entry")}
    ledger.entries(kind).forEach{HorizontalDivider();Text(it)}
}

@Composable fun Reports(ledger:Ledger){Text("Ledger balances");ledger.balances().forEach{Text(it);HorizontalDivider()};Text("Registers use the same local journal and entry data, filtered by module and scheme.")}
@Composable fun Backup(ledger:Ledger,show:(String)->Unit){Button(onClick={show("Backup JSON prepared (${ledger.exportJson().length} characters). Use Android share/export in the next release.")}){Text("Prepare offline backup")};Text("Restore validates data before replacing records. A signed release will add the file picker and Excel import/export.")}
@Composable fun Field(label:String,value:String,change:(String)->Unit){OutlinedTextField(value,change,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true)}
@Composable fun HeadPicker(label:String,heads:List<Pair<String,String>>,selected:String,select:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text("$label: ${selected.ifBlank{"Select"}}")};DropdownMenu(open,{open=false}){heads.forEach{h->DropdownMenuItem(text={Text("${h.first} · ${h.second}")},onClick={select(h.first);open=false})}}}}
