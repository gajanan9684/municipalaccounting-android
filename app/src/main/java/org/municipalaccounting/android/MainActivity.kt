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

private val modules = listOf("Overview","Account heads","Funds & schemes","Budget","Grants","Receipts & vouchers","Form 64 payments","Journals","Deposit slips","Cheque controls","Bank reconciliation","Bank & cash","Investments","Loans","Deposits","Advances","TDS acknowledgements","Registers","Reports","Settings","Backup & restore")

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
                "Budget" -> Budget(ledger,{revision++},{message=it})
                "Grants" -> Grants(ledger,{revision++},{message=it})
                "Form 64 payments" -> Payments(ledger,{revision++},{message=it})
                "Bank & cash" -> Banks(ledger,{revision++},{message=it})
                "Registers" -> Registers(ledger)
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

@Composable fun Budget(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var code by remember{mutableStateOf("")};var category by remember{mutableStateOf("Revenue receipt")};var year by remember{mutableStateOf("2026-27")};var amount by remember{mutableStateOf("")};var authority by remember{mutableStateOf("")}; val heads=remember{ledger.budgetHeads()}; val selected=heads.firstOrNull{it.first==code}
    Text("Budget allocation · 13-digit budget master from Budget_Preparation_Budget_wiseBULD.xlsx"); Field("Budget code (13 digits)",code){code=it}; if(selected!=null) Text("${selected.first} · ${selected.second}\nClassification from digit 4: ${classificationLabel(selected.first)}",color=MaterialTheme.colorScheme.primary); else if(code.isNotBlank()) Text("Enter/select an exact code from the uploaded master",color=MaterialTheme.colorScheme.error)
    heads.filter{code.isBlank() || it.first.startsWith(code) || it.second.contains(code,ignoreCase=true)}.take(8).forEach{h->TextButton(onClick={code=h.first},modifier=Modifier.fillMaxWidth()){Text("${h.first} · ${h.second}")}}
    Field("Budget part",category){category=it};Field("Financial year",year){year=it};Field("Sanctioned amount ₹",amount){amount=it};Field("Authority / resolution",authority){authority=it}
    Button(onClick={runCatching{ledger.addBudget(code,category,year,amount,authority)}.onSuccess{refresh();fail("Budget allocation saved")}.onFailure{fail(it.message?:"Cannot save budget")}}){Text("Save budget allocation")}; ledger.budgets().forEach{HorizontalDivider();Text(it)}
}

fun classificationLabel(code:String):String = when(code.getOrNull(3)) {'1'->"Income / revenue receipt";'2'->"Expense / revenue or capital expenditure";'3'->"Liability";'4'->"Asset";else->"Invalid"}

@Composable fun Grants(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var scheme by remember{mutableStateOf("")};var nature by remember{mutableStateOf("Capital")};var authority by remember{mutableStateOf("")};var period by remember{mutableStateOf("")};var sanctioned by remember{mutableStateOf("")};var received by remember{mutableStateOf("")}
    Text("Grant register · each scheme is tracked independently");Field("Grant / scheme name",scheme){scheme=it};Field("Nature of grant (Capital / Revenue)",nature){nature=it};Field("Sanctioning authority",authority){authority=it};Field("Grant period",period){period=it};Field("Sanctioned amount ₹",sanctioned){sanctioned=it};Field("Received amount ₹",received){received=it}
    Button(onClick={runCatching{ledger.addGrant(scheme,nature,authority,period,sanctioned,received)}.onSuccess{refresh();fail("Grant saved")}.onFailure{fail(it.message?:"Cannot save grant")}}){Text("Save grant receipt")};ledger.grants().forEach{HorizontalDivider();Text(it)}
}

@Composable fun Payments(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var date by remember{mutableStateOf(java.time.LocalDate.now().toString())};var scheme by remember{mutableStateOf("")};var voucher by remember{mutableStateOf("")};var account by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var cheque by remember{mutableStateOf("")}
    Text("Form No. 64 payment · scheme is mandatory so expenditure cannot hit another grant");Field("Payment date YYYY-MM-DD",date){date=it};Field("Scheme / grant name",scheme){scheme=it};Field("Voucher number",voucher){voucher=it};Field("Account head (7 digits)",account){account=it};Field("Gross amount ₹",amount){amount=it};Field("Cheque number (optional)",cheque){cheque=it}
    Button(onClick={runCatching{ledger.addPayment(date,scheme,voucher,account,amount,cheque)}.onSuccess{refresh();fail("Form 64 payment saved")}.onFailure{fail(it.message?:"Cannot save payment")}}){Text("Post Form 64 payment")};ledger.payments().forEach{HorizontalDivider();Text(it)}
}

@Composable fun Banks(ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    var name by remember{mutableStateOf("")};var account by remember{mutableStateOf("")};var ifsc by remember{mutableStateOf("")};var ledgerCode by remember{mutableStateOf("")}
    Text("Bank and cash master · bank ledger head is separate from the bank account number");Field("Bank name",name){name=it};Field("Account number",account){account=it};Field("IFSC",ifsc){ifsc=it};Field("Bank ledger head (7 digits)",ledgerCode){ledgerCode=it}
    Button(onClick={runCatching{ledger.addBank(name,account,ifsc,ledgerCode)}.onSuccess{refresh();fail("Bank account saved")}.onFailure{fail(it.message?:"Cannot save bank")}}){Text("Save bank account")};ledger.banks().forEach{HorizontalDivider();Text(it)}
}

@Composable fun Registers(ledger:Ledger) { Text("Grant register");ledger.grants().forEach{HorizontalDivider();Text(it)};Text("\nForm 64 payment register");ledger.payments().forEach{HorizontalDivider();Text(it)};Text("\nEdit trail");ledger.auditTrail().take(30).forEach{HorizontalDivider();Text(it)} }

@Composable fun GenericModule(page:String,ledger:Ledger,refresh:()->Unit,fail:(String)->Unit) {
    val kind=page; var date by remember{mutableStateOf(java.time.LocalDate.now().toString())};var title by remember{mutableStateOf("")};var detail by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var scheme by remember{mutableStateOf("")}
    Text(when(page){"Funds & schemes"->"Set up council funds and grant schemes. Scheme names remain separate from grant names.";"Receipts & vouchers"->"Record receipts, direct payments, bill payments, contra, opening and journal voucher references.";"Deposit slips"->"Record cash, contra, petty-cash and cheque/DD deposit slips.";"Cheque controls"->"Record stop-payment and replacement-cheque instructions against a bank.";"Bank reconciliation"->"Record reconciliation reference, statement date and cleared/un-cleared status.";"Investments"->"Maintain fixed deposits, government bonds, treasury bills, mutual funds and term deposits.";"Loans"->"Maintain state, central, HUDCO, bank and externally aided loans.";"Deposits"->"Maintain security, EMD, retention, water connection and shop deposits.";"Advances"->"Maintain employee, contractor and other advances with adjustment/recovery status.";"TDS acknowledgements"->"Record financial year, quarter, BSR code, challan serial and deposited amount.";"Settings"->"Maintain financial year, backdated-entry controls, bill-payment days and council metadata.";else->"Record and review $page."})
    Field("Date YYYY-MM-DD",date){date=it};Field("Reference / name",title){title=it};Field("Details / authority / voucher",detail){detail=it};Field("Amount ₹ (optional)",amount){amount=it};Field("Scheme (required for grant and Form 64)",scheme){scheme=it}
    Button(onClick={runCatching{ledger.addEntry(kind,date,title,detail,amount,scheme)}.onSuccess{refresh();fail("$page entry saved")}.onFailure{fail(it.message?:"Cannot save")}}){Text("Save $page entry")}
    ledger.entries(kind).forEach{HorizontalDivider();Text(it)}
}

@Composable fun Reports(ledger:Ledger){Text("Ledger balances");ledger.balances().forEach{Text(it);HorizontalDivider()};Text("Registers use the same local journal and entry data, filtered by module and scheme.")}
@Composable fun Backup(ledger:Ledger,show:(String)->Unit){Button(onClick={show("Backup JSON prepared (${ledger.exportJson().length} characters). Copy this JSON to a secure offline location.")}){Text("Prepare offline backup")};Text("All operational records remain on this device. The audit trail records additions; use Android system backup for the database file.")}
@Composable fun Field(label:String,value:String,change:(String)->Unit){OutlinedTextField(value,change,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true)}
@Composable fun HeadPicker(label:String,heads:List<Pair<String,String>>,selected:String,select:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text("$label: ${selected.ifBlank{"Select"}}")};DropdownMenu(open,{open=false}){heads.forEach{h->DropdownMenuItem(text={Text("${h.first} · ${h.second}")},onClick={select(h.first);open=false})}}}}
