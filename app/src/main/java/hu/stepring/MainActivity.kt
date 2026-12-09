package hu.stepring

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateRequest
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime
import java.text.NumberFormat
import java.util.Locale

private val Bg=Color(0xFF0F1115)
private val Panel=Color(0xFF181B21)
private val MainText=Color(0xFFECEEF2)
private val Muted=Color(0xFF8C929E)
private val Track=Color(0xFF3A3F48)
private val Accent=Color(0xFF5EC4A0)
private val Warm=Color(0xFFF0BE5A)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  window.statusBarColor=android.graphics.Color.rgb(15,17,21)
  window.navigationBarColor=android.graphics.Color.rgb(15,17,21)
  setContent{StepRingApp()}
 }
}

@Composable
private fun StepRingApp(){
 val context=androidx.compose.ui.platform.LocalContext.current
 val scope=rememberCoroutineScope()
 val prefs=remember{context.getSharedPreferences("stepring",0)}
 var steps by remember{mutableIntStateOf(prefs.getInt("steps",0))}
 var goal by remember{mutableIntStateOf(prefs.getInt("goal",8500))}
 var goalInput by remember{mutableStateOf(goal.toString())}
 var status by remember{mutableStateOf("Kapcsold össze az egészségügyi adatforrást.")}
 var connected by remember{mutableStateOf(false)}
 val percent=(steps*100f/goal.coerceAtLeast(1)).toInt()
 val remaining=(goal-steps).coerceAtLeast(0)
 fun persist(newSteps:Int=steps,newGoal:Int=goal){
  prefs.edit().putInt("steps",newSteps).putInt("goal",newGoal).apply()
  StepWidgetProvider.updateAll(context,newSteps,newGoal)
 }
 suspend fun refreshSteps(){
  try{
   val client=HealthConnectClient.getOrCreate(context)
   val granted=client.permissionController.getGrantedPermissions()
   val readSteps=HealthPermission.getReadPermission(StepsRecord::class)
   if(readSteps !in granted){connected=false;status="A lépések olvasásához engedélyezd a hozzáférést.";return}
   val zone=ZonedDateTime.now().zone
   val start=ZonedDateTime.now().toLocalDate().atStartOfDay(zone).toInstant()
   val result=client.aggregate(AggregateRequest(
    metrics=setOf(StepsRecord.COUNT_TOTAL),
    timeRangeFilter=TimeRangeFilter.between(start,Instant.now())
   ))
   val total=(result[StepsRecord.COUNT_TOTAL]?:0L).toInt()
   steps=total;persist(newSteps=total);connected=true;status="Sikeres kapcsolat · adatok frissítve"
  }catch(e:Exception){
   connected=false
   status=when(e){
    is SecurityException -> "Nincs engedély a lépésszám olvasásához. Engedélyezd a Health Connectben."
    else -> "Nem sikerült adatot olvasni: ellenőrizd a Health Connect beállításait."
   }
  }
 }
 val permissionLauncher=rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()){granted->
  val readSteps=HealthPermission.getReadPermission(StepsRecord::class)
  if(readSteps in granted)scope.launch{refreshSteps()}
  else {connected=false;status="Az engedélykérést elutasítottad. A Health Connectben később is engedélyezheted."}
 }
 fun connectHealth(){
  when(HealthConnectClient.getSdkStatus(context,HealthConnectClient.DEFAULT_PROVIDER_PACKAGE_NAME)){
   HealthConnectClient.SDK_AVAILABLE -> scope.launch{
    try{
     val client=HealthConnectClient.getOrCreate(context)
     val readSteps=HealthPermission.getReadPermission(StepsRecord::class)
     val granted=client.permissionController.getGrantedPermissions()
     if(readSteps in granted)refreshSteps()
     else permissionLauncher.launch(setOf(readSteps))
    }catch(_:Exception){status="Nem sikerült elérni a Health Connectet. Ellenőrizd, hogy engedélyezve van-e."}
   }
   HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
    status="A Health Connect frissítést igényel. Nyisd meg a Play Áruházat a frissítéshez."
    try{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id=com.google.android.apps.healthdata")))}catch(_:Exception){}
   }
   else -> {
    status="A Health Connect nem érhető el. Android 13 vagy régebbi rendszeren telepítsd a Play Áruházból."
    try{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")))}catch(_:Exception){}
   }
  }
 }
 LaunchedEffect(Unit){persist()}
 MaterialTheme(colorScheme=darkColorScheme(background=Bg,surface=Panel,primary=Accent,onBackground=MainText,onSurface=MainText)){
  Surface(Modifier.fillMaxSize(),color=Bg){
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=22.dp,vertical=18.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(42.dp).background(Accent.copy(alpha=.13f),CircleShape),contentAlignment=Alignment.Center){BrandMark(Modifier.size(27.dp))}
     Spacer(Modifier.width(11.dp))
     Column(Modifier.weight(1f)){Text("StepRing",color=MainText,fontSize=21.sp,fontWeight=FontWeight.Bold);Text("NAPI AKTIVITÁS",color=Muted,fontSize=10.sp,letterSpacing=1.8.sp,fontWeight=FontWeight.SemiBold)}
     Surface(color=if(connected)Accent.copy(alpha=.13f) else Color(0xFF22262D),shape=CircleShape){Text(if(connected)"CSATLAKOZVA" else "MAI NAP",Modifier.padding(horizontal=11.dp,vertical=7.dp),color=if(connected)Accent else Muted,fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}
    }
    Spacer(Modifier.height(27.dp))
    Surface(Modifier.fillMaxWidth(),color=Panel,shape=RoundedCornerShape(28.dp)){
     Column(Modifier.padding(top=25.dp,bottom=23.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Text("A mai haladásod",color=Muted,fontSize=14.sp,fontWeight=FontWeight.Medium)
      Spacer(Modifier.height(7.dp))
      Box(Modifier.size(244.dp),contentAlignment=Alignment.Center){
       ProgressRings(steps,goal,Modifier.fillMaxSize())
       Column(horizontalAlignment=Alignment.CenterHorizontally){
        Text(NumberFormat.getIntegerInstance(Locale("hu","HU")).format(steps),color=MainText,fontSize=37.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
        Text("LÉPÉS",color=Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
        Spacer(Modifier.height(9.dp));Text("$percent%",color=Accent,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
       }
      }
      Text(if(remaining==0)"Elérted a mai célodat. Szép munka!" else "Még ${NumberFormat.getIntegerInstance(Locale("hu","HU")).format(remaining)} lépés a célodig",color=if(remaining==0)Accent else Muted,fontSize=13.sp,fontWeight=FontWeight.Medium)
      Spacer(Modifier.height(20.dp));HorizontalDivider(color=Track.copy(alpha=.55f),modifier=Modifier.padding(horizontal=22.dp));Spacer(Modifier.height(17.dp))
      Row(Modifier.fillMaxWidth().padding(horizontal=25.dp),horizontalArrangement=Arrangement.SpaceEvenly){
       Metric("NAPI CÉL",NumberFormat.getIntegerInstance(Locale("hu","HU")).format(goal))
       Box(Modifier.width(1.dp).height(34.dp).background(Track))
       Metric("TELJESÍTVE","$percent%")
      }
     }
    }
    Spacer(Modifier.height(17.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
     InfoTile("ÁTTEKINTÉS",if(steps>=goal)"Cél teljesítve" else "Jó úton haladsz",Accent,Modifier.weight(1f))
     InfoTile("HÁTRALÉVŐ",NumberFormat.getIntegerInstance(Locale("hu","HU")).format(remaining),Warm,Modifier.weight(1f))
    }
    Spacer(Modifier.height(18.dp))
    Button(onClick={connectHealth()},colors=ButtonDefaults.buttonColors(containerColor=Accent,contentColor=Bg),shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().height(54.dp)){
     Text(if(connected)"Lépésszám frissítése" else "Health Connect csatlakoztatása",fontWeight=FontWeight.Bold,fontSize=15.sp)
    }
    Spacer(Modifier.height(8.dp));Text(status,color=Muted,fontSize=11.sp)
    Spacer(Modifier.height(20.dp))
    Surface(Modifier.fillMaxWidth(),color=Panel,shape=RoundedCornerShape(22.dp)){
     Column(Modifier.padding(18.dp)){
      Text("Saját napi cél",color=MainText,fontSize=17.sp,fontWeight=FontWeight.Bold)
      Spacer(Modifier.height(4.dp));Text("Állítsd be a számodra megfelelő lépésszámot.",color=Muted,fontSize=12.sp);Spacer(Modifier.height(14.dp))
      Row(verticalAlignment=Alignment.CenterVertically){
       OutlinedTextField(value=goalInput,onValueChange={goalInput=it.filter(Char::isDigit).take(6)},modifier=Modifier.weight(1f),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),label={Text("Lépés / nap")},colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=Accent,focusedLabelColor=Accent,cursorColor=Accent))
       Spacer(Modifier.width(10.dp))
       Button(onClick={val value=goalInput.toIntOrNull();if(value!=null&&value in 100..100000){goal=value;persist(newGoal=value)}else goalInput=goal.toString()},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF22262D),contentColor=Accent),shape=RoundedCornerShape(13.dp),modifier=Modifier.height(54.dp)){Text("Mentés",fontWeight=FontWeight.Bold)}
      }
     }
    }
    Spacer(Modifier.height(22.dp));Text("A lépésszám a Health Connectből származik.",color=Muted,fontSize=11.sp)
    Text("STEP BY STEP  ·  DAY BY DAY",color=Track,fontSize=9.sp,letterSpacing=2.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp))
   }
  }
 }
}

@Composable private fun Metric(label:String,value:String){
 Column(horizontalAlignment=Alignment.CenterHorizontally){Text(value,color=MainText,fontSize=18.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(3.dp));Text(label,color=Muted,fontSize=9.sp,letterSpacing=1.2.sp,fontWeight=FontWeight.Bold)}
}
@Composable private fun InfoTile(title:String,value:String,tint:Color,modifier:Modifier=Modifier){
 Surface(modifier,color=Panel,shape=RoundedCornerShape(19.dp)){Column(Modifier.padding(15.dp)){Text(title,color=Muted,fontSize=9.sp,letterSpacing=1.2.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(7.dp));Text(value,color=tint,fontSize=15.sp,fontWeight=FontWeight.Bold)}}
}
@Composable private fun BrandMark(modifier:Modifier=Modifier){
 Canvas(modifier){val sw=size.minDimension*.13f;drawCircle(Accent,style=Stroke(sw,cap=StrokeCap.Round));drawArc(Accent,-90f,245f,false,style=Stroke(sw*1.65f,cap=StrokeCap.Round));drawCircle(Bg,radius=sw*.7f);drawCircle(Accent,radius=sw*.7f)}
}
@Composable private fun ProgressRings(steps:Int,goal:Int,modifier:Modifier=Modifier){
 val progress=steps.toFloat()/goal.coerceAtLeast(1)
 Canvas(modifier.padding(12.dp)){
  val rings=kotlin.math.ceil(progress.toDouble()).toInt().coerceIn(1,4);val stroke=size.minDimension*.035f
  for(i in 0 until rings){
   val inset=i*stroke*2.5f;val diameter=size.minDimension-inset*2-stroke;if(diameter<=0f)continue
   val origin=androidx.compose.ui.geometry.Offset((size.width-diameter)/2f,(size.height-diameter)/2f)
   val arcSize=androidx.compose.ui.geometry.Size(diameter,diameter)
   drawArc(Track,-90f,360f,false,origin,arcSize,style=Stroke(stroke,cap=StrokeCap.Round))
   val portion=(progress-i).coerceIn(0f,1f)
   if(portion>0f)drawArc(Accent,-90f,360f*portion,false,origin,arcSize,style=Stroke(stroke,cap=StrokeCap.Round))
  }
 }
}