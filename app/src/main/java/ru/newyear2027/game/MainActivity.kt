package ru.newyear2027.game

import android.os.Bundle
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF071526)
private val Panel = Color(0xFF10243A)
private val Gold = Color(0xFFFFD166)
private val Ice = Color(0xFF8DE4F2)
private val Snow = Color(0xFFF3FAFF)
private const val APP_VERSION = "1.9"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NewYearGame() }
    }
}

private data class Stage(
    val title: String, val place: String, val description: String, val emoji: String,
    val digit: String, val question: String, val answers: List<String>,
    val correct: Int, val reward: String
)

private val stages = listOf(
    Stage("Заснеженная деревня", "Площадь подарков",
        "В деревне погасли фонари. Снеговик просит найти три волшебные снежинки, чтобы зажечь праздничную гирлянду.",
        "🏘️", "2", "Что нужно повесить на ёлку, чтобы она засияла?",
        listOf("Сапоги", "Гирлянду", "Кастрюлю"), 1, "Первая цифра — 2"),
    Stage("Ледяной дворец", "Зал зеркал",
        "Снегурочка случайно заморозила дверь. Найди три ледяных кристалла и подбери ответ к загадке дворца.",
        "🏰", "0", "Что зимой падает с неба и тает на ладони?",
        listOf("Снежинка", "Лист", "Яблоко"), 0, "Вторая цифра — 0"),
    Stage("Заколдованный лес", "Тропа светлячков",
        "Лесные огоньки потеряли дорогу домой. Собери три искры, помоги зайцу и разбуди старую ель.",
        "🌲", "2", "Как называется дом белки?",
        listOf("Берлога", "Дупло", "Нора"), 1, "Третья цифра — 2"),
    Stage("Башня времени", "Часовой механизм",
        "Морозный колдун спрятал последнюю цифру внутри часов. Пройди последнее испытание и верни Новый год!",
        "🕰️", "7", "Сколько дней в одной неделе?",
        listOf("Пять", "Семь", "Десять"), 1, "Последняя цифра — 7")
)

@Composable
private fun NewYearGame() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("newyear2027_progress", android.content.Context.MODE_PRIVATE) }
    var screen by rememberSaveable { mutableStateOf(if (prefs.getBoolean("welcomeSurveyDone", false)) (prefs.getString("screen", "menu") ?: "menu") else "welcomeSurvey") }
    var newYearPlan by rememberSaveable { mutableStateOf(prefs.getString("newYearPlan", "С семьёй") ?: "С семьёй") }
    var newYearWish by rememberSaveable { mutableStateOf(prefs.getString("newYearWish", "Счастья и здоровья") ?: "Счастья и здоровья") }
    var hero by rememberSaveable { mutableStateOf(prefs.getString("hero", "Дед Мороз") ?: "Дед Мороз") }
    var stageIndex by rememberSaveable { mutableIntStateOf(prefs.getInt("stageIndex", 0).coerceIn(0, stages.lastIndex)) }
    var steps by rememberSaveable { mutableIntStateOf(prefs.getInt("steps", 0)) }
    var flakes by rememberSaveable { mutableIntStateOf(prefs.getInt("flakes", 0).coerceIn(0, 3)) }
    var digits by rememberSaveable { mutableStateOf(prefs.getString("digits", "") ?: "") }
    var message by rememberSaveable { mutableStateOf(prefs.getString("message", "Исследуй локацию и найди волшебные снежинки.") ?: "") }
    var puzzleOpen by rememberSaveable { mutableStateOf(prefs.getBoolean("puzzleOpen", false)) }
    var completed by rememberSaveable { mutableStateOf(prefs.getBoolean("completed", false)) }
    var coins by rememberSaveable { mutableIntStateOf(prefs.getInt("coins", 0)) }
    var bossHealth by rememberSaveable { mutableIntStateOf(prefs.getInt("bossHealth", 3).coerceIn(0, 3)) }
    var heroHealth by rememberSaveable { mutableIntStateOf(prefs.getInt("heroHealth", 3).coerceIn(0, 3)) }
    var gifts by rememberSaveable { mutableIntStateOf(prefs.getInt("gifts", 0)) }
    var giftFound by rememberSaveable { mutableStateOf(prefs.getBoolean("giftFound", false)) }
    var sideQuestDone by rememberSaveable { mutableStateOf(prefs.getBoolean("sideQuestDone", false)) }
    var musicOn by rememberSaveable { mutableStateOf(prefs.getBoolean("musicOn", true)) }
    var evgeshaProgress by rememberSaveable { mutableIntStateOf(prefs.getInt("evgeshaProgress", 0).coerceIn(0, 10)) }
    var evgeshaHearts by rememberSaveable { mutableIntStateOf(prefs.getInt("evgeshaHearts", 3).coerceIn(0, 3)) }
    var evgeshaDone by rememberSaveable { mutableStateOf(prefs.getBoolean("evgeshaDone", false)) }
    var evgeshaMessage by rememberSaveable { mutableStateOf("Евгеша преградил дорогу! Реши 10 примеров, чтобы пройти дальше.") }
    var natahaProgress by rememberSaveable { mutableIntStateOf(prefs.getInt("natahaProgress", 0).coerceIn(0, 8)) }
    var natahaHearts by rememberSaveable { mutableIntStateOf(prefs.getInt("natahaHearts", 3).coerceIn(0, 3)) }
    var natahaDone by rememberSaveable { mutableStateOf(prefs.getBoolean("natahaDone", false)) }
    var auroraDone by rememberSaveable { mutableStateOf(prefs.getBoolean("auroraDone", false)) }
    var cometProgress by rememberSaveable { mutableIntStateOf(prefs.getInt("cometProgress", 0).coerceIn(0, 5)) }
    var cometHearts by rememberSaveable { mutableIntStateOf(prefs.getInt("cometHearts", 3).coerceIn(0, 3)) }
    var cometDone by rememberSaveable { mutableStateOf(prefs.getBoolean("cometDone", false)) }
    var cometMessage by rememberSaveable { mutableStateOf("Полярная комета раскололась на пять искр. Выбери безопасный путь и собери их!") }
    var natahaMessage by rememberSaveable { mutableStateOf("Натаха охраняет праздничный бар безалкогольных коктейлей. Ответь на 8 вопросов, чтобы пройти!") }
    LaunchedEffect(musicOn) { prefs.edit().putBoolean("musicOn", musicOn).apply() }
    val musicTheme = when (screen) {
        "game", "sideQuest", "stageComplete" -> stageIndex
        "boss" -> 4
        "evgesha" -> 5
        "nataha" -> 6
        "aurora" -> 7
        "comet" -> 8
        else -> 9
    }
    val musicTrack = remember(musicTheme) { createMissionMusicTrack(musicTheme) }
    LaunchedEffect(musicOn, musicTrack) {
        if (musicOn) {
            if (musicTrack.playState != AudioTrack.PLAYSTATE_PLAYING) musicTrack.play()
        } else if (musicTrack.playState == AudioTrack.PLAYSTATE_PLAYING) musicTrack.pause()
    }
    DisposableEffect(musicTrack) {
        onDispose { try { musicTrack.pause(); musicTrack.flush(); musicTrack.release() } catch (_: Exception) {} }
    }
    var updateStatus by rememberSaveable { mutableStateOf("Установлена версия $APP_VERSION") }
    var updateBusy by rememberSaveable { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    var playerX by rememberSaveable { mutableIntStateOf(prefs.getInt("playerX", 2).coerceIn(0, 4)) }
    var playerY by rememberSaveable { mutableIntStateOf(prefs.getInt("playerY", 1).coerceIn(0, 2)) }
    LaunchedEffect(screen, hero, stageIndex, steps, flakes, digits, message, puzzleOpen, completed, coins, bossHealth, heroHealth, gifts, giftFound, sideQuestDone, playerX, playerY, evgeshaProgress, evgeshaHearts, evgeshaDone, natahaProgress, natahaHearts, natahaDone, auroraDone, cometProgress, cometHearts, cometDone) {
        prefs.edit()
            .putString("screen", screen).putString("hero", hero)
            .putInt("stageIndex", stageIndex).putInt("steps", steps)
            .putInt("flakes", flakes).putString("digits", digits)
            .putString("message", message).putBoolean("puzzleOpen", puzzleOpen)
            .putBoolean("completed", completed).putInt("coins", coins)
            .putInt("bossHealth", bossHealth).putInt("heroHealth", heroHealth).putInt("gifts", gifts)
            .putBoolean("giftFound", giftFound).putBoolean("sideQuestDone", sideQuestDone).putInt("playerX", playerX)
            .putInt("playerY", playerY).putInt("evgeshaProgress", evgeshaProgress)
            .putInt("evgeshaHearts", evgeshaHearts).putBoolean("evgeshaDone", evgeshaDone)
            .putInt("natahaProgress", natahaProgress).putInt("natahaHearts", natahaHearts).putBoolean("natahaDone", natahaDone)
            .putBoolean("auroraDone", auroraDone)
            .putInt("cometProgress", cometProgress).putInt("cometHearts", cometHearts)
            .putBoolean("cometDone", cometDone).apply()
    }
    val stage = stages[stageIndex]
    val gradient = Brush.verticalGradient(listOf(Color(0xFF12395A), Night, Color(0xFF030B15)))

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Ice, secondary = Gold, background = Night,
        surface = Panel, onPrimary = Night, onSecondary = Night,
        onBackground = Snow, onSurface = Snow
    )) {
        Box(Modifier.fillMaxSize().background(gradient)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Header(coins, digits, gifts)
                Spacer(Modifier.height(18.dp))
                when (screen) {
                    "welcomeSurvey" -> WelcomeSurveyScreen(
                        plan = newYearPlan, wish = newYearWish,
                        onPlan = { newYearPlan = it }, onWish = { newYearWish = it },
                        onFinish = {
                            prefs.edit().putBoolean("welcomeSurveyDone", true)
                                .putString("newYearPlan", newYearPlan).putString("newYearWish", newYearWish).apply()
                            screen = "menu"
                        }
                    )
                    "menu" -> MenuScreen(
                        newYearPlan = newYearPlan, newYearWish = newYearWish,
                        evgeshaProgress = evgeshaProgress, evgeshaDone = evgeshaDone, onMiniBoss = { screen = "evgesha" },
                        natahaProgress = natahaProgress, natahaDone = natahaDone, onNataha = { screen = "nataha" },
                        auroraDone = auroraDone, onAurora = { screen = "aurora" },
                        cometProgress = cometProgress, cometDone = cometDone, onComet = { screen = "comet" },
                        onStart = {
                            stageIndex = 0; steps = 0; flakes = 0; digits = ""
                            coins = 0; completed = false; puzzleOpen = false; bossHealth = 3; heroHealth = 3
                            gifts = 0; giftFound = false; sideQuestDone = false
                            playerX = 2; playerY = 1
                            message = "Выбери героя и отправляйся спасать Новый год."
                            screen = "heroes"
                        },
                        onContinue = { screen = if (completed) "final" else "game" },
                        hasProgress = digits.isNotEmpty() || stageIndex > 0 || flakes > 0,
                        updateStatus = updateStatus,
                        updateBusy = updateBusy,
                        musicOn = musicOn, onToggleMusic = { musicOn = !musicOn },
                        onCheckUpdates = {
                            if (!updateBusy) {
                                updateScope.launch {
                                    updateBusy = true
                                    updateStatus = "Проверяю GitHub Releases…"
                                    updateStatus = try {
                                        checkForGameUpdate(context)
                                    } catch (e: Exception) {
                                        "Не удалось проверить обновления: ${e.message ?: "ошибка сети"}"
                                    }
                                    updateBusy = false
                                }
                            }
                        }
                    )
                    "evgesha" -> EvgeshaScreen(
                        progress = evgeshaProgress, hearts = evgeshaHearts, done = evgeshaDone,
                        message = evgeshaMessage,
                        onAnswer = { correct ->
                            if (correct) {
                                if (evgeshaProgress < 10) { evgeshaProgress += 1; coins += 10 }
                                if (evgeshaProgress >= 10) {
                                    evgeshaDone = true; coins += 100
                                    evgeshaMessage = "Евгеша повержен! Ты решил все 10 примеров и получил бонус 100 монет! 🎉"
                                } else evgeshaMessage = "Правильно! Попадание по Евгеше! +10 монет."
                            } else {
                                evgeshaHearts = (evgeshaHearts - 1).coerceAtLeast(0)
                                evgeshaMessage = if (evgeshaHearts == 0) {
                                    evgeshaHearts = 3
                                    "Евгеша контратаковал! Сердца восстановлены, продолжай с того же примера."
                                } else "Неверно! Евгеша атакует. Осталось сердец: $evgeshaHearts."
                            }
                        },
                        onRestart = {
                            evgeshaProgress = 0; evgeshaHearts = 3; evgeshaDone = false
                            evgeshaMessage = "Начинаем испытание заново. Реши 10 примеров!"
                        },
                        onBack = { screen = "menu" }
                    )
                    "comet" -> CometChaseScreen(
                        progress = cometProgress, hearts = cometHearts, done = cometDone, message = cometMessage,
                        onChoose = { correct ->
                            if (correct) {
                                if (cometProgress < 5) { cometProgress += 1; coins += 25 }
                                if (cometProgress >= 5) {
                                    if (!cometDone) coins += 250
                                    cometDone = true
                                    cometMessage = "Полярная комета собрана! Ты спас сияние и получил награду! +250 монет 🌠"
                                } else cometMessage = "Верный маршрут! +25 монет. Комета оставила следующую искру впереди."
                            } else {
                                cometHearts = (cometHearts - 1).coerceAtLeast(0)
                                if (cometHearts == 0) {
                                    cometHearts = 3
                                    cometMessage = "Ледяной вихрь отбросил тебя к последнему маяку. Сердца восстановлены — попробуй снова!"
                                } else cometMessage = "Ловушка! Осталось сердец: $cometHearts. Ищи другой путь."
                            }
                        },
                        onRestart = { cometProgress = 0; cometHearts = 3; cometMessage = "Новый забег! Найди пять искр Полярной кометы." },
                        onBack = { screen = "menu" }
                    )
                    "aurora" -> AuroraMemoryScreen(
                        rewardClaimed = auroraDone,
                        onWin = { if (!auroraDone) { auroraDone = true; coins += 200 } },
                        onBack = { screen = "menu" }
                    )
                    "nataha" -> NatahaScreen(
                        progress = natahaProgress, hearts = natahaHearts, done = natahaDone, message = natahaMessage,
                        onAnswer = { correct ->
                            if (correct) {
                                if (natahaProgress < 8) { natahaProgress += 1; coins += 15 }
                                if (natahaProgress >= 8) {
                                    if (!natahaDone) coins += 150
                                    natahaDone = true
                                    natahaMessage = "Натаха признала твою смекалку! Все 8 вопросов пройдены. +150 монет! 🎉"
                                } else natahaMessage = "Верно! +15 монет. Натаха задаёт следующий вопрос."
                            } else {
                                natahaHearts = (natahaHearts - 1).coerceAtLeast(0)
                                if (natahaHearts == 0) {
                                    natahaHearts = 3
                                    natahaMessage = "Натаха устроила ледяную паузу! Сердца восстановлены, вопрос тот же."
                                } else natahaMessage = "Не угадал! Осталось сердец: $natahaHearts. Попробуй ещё."
                            }
                        },
                        onRestart = { natahaProgress = 0; natahaHearts = 3; natahaDone = false; natahaMessage = "Новый раунд! 8 вопросов — и победа." },
                        onBack = { screen = "menu" }
                    )
                    "heroes" -> HeroScreen(hero, onSelect = { hero = it }, onBegin = {
                        screen = "game"; message = "$hero отправляется спасать Новый год!"
                    })
                    "game" -> GameScreen(
                        stage = stage, hero = hero, stageIndex = stageIndex, steps = steps,
                        flakes = flakes, digits = digits, message = message, puzzleOpen = puzzleOpen,
                        giftFound = giftFound,
                        sideQuestDone = sideQuestDone,
                        onSideQuest = { screen = "sideQuest" },
                        playerX = playerX, playerY = playerY,
                        onPositionChange = { x, y -> playerX = x; playerY = y },
                        onMove = { direction ->
                            steps += 1
                            message = when (direction) {
                                "up" -> "Ты пробираешься дальше по заснеженной тропе."
                                "down" -> "Ты осматриваешь следы позади себя."
                                "left" -> "Слева мерцает загадочный огонёк."
                                else -> "Справа слышен тихий звон колокольчика."
                            }
                        },
                        onSearch = { atTarget, atGift ->
                            if (steps < 3) {
                                message = "Сначала исследуй карту: сделай ещё ${3 - steps} шага."
                            } else if (atGift && !giftFound) {
                                giftFound = true; gifts += 1; coins += 15
                                message = "Секретный подарок найден! 🎁 +15 монет. Он добавлен в коллекцию."
                            } else if (!atTarget) {
                                message = "Здесь пусто. Ищи мерцающую снежинку на другой клетке карты."
                            } else if (flakes < 3) {
                                flakes += 1; coins += 5
                                message = when (flakes) {
                                    1 -> "Нашёл первую снежинку! +5 подарочных монет."
                                    2 -> "Нашёл вторую! Продолжай исследовать карту. +5 монет."
                                    else -> "Все три снежинки собраны! Хранитель готовит загадку."
                                }
                                if (flakes == 3) puzzleOpen = true
                            }
                        },
                        onAnswer = { answer ->
                            if (answer == stage.correct && !sideQuestDone) {
                                message = "Ответ верный! Но хранитель просит сначала выполнить его побочное задание из трёх загадок."
                            } else if (answer == stage.correct) {
                                digits += stage.digit; coins += 25
                                message = "Верно! ${stage.reward}. Получено +25 монет."
                                puzzleOpen = false
                                if (stageIndex == 3) { screen = "boss"; bossHealth = 3; heroHealth = 3 }
                                else { screen = "stageComplete" }
                            } else {
                                message = "Не совсем! Попробуй ещё раз. Подсказка: внимательно прочитай загадку."
                            }
                        },
                        onMenu = { screen = "menu" }
                    )
                    "sideQuest" -> SideQuestScreen(stageIndex, sideQuestDone,
                        onComplete = { sideQuestDone = true; coins += 50; message = "Побочный квест выполнен! +50 монет!"; screen = "game" },
                        onBack = { screen = "game" })
                    "stageComplete" -> StageComplete(stageIndex, digits, coins, onNext = {
                        stageIndex += 1; steps = 0; flakes = 0; puzzleOpen = false; giftFound = false; sideQuestDone = false
                        playerX = 2; playerY = 1
                        message = "Новая локация ждёт! Найди три снежинки."
                        screen = "game"
                    })
                    "boss" -> BossScreen(health = bossHealth, heroHealth = heroHealth, message = message, onHit = {
                        if (bossHealth > 1) {
                            bossHealth -= 1; coins += 10
                            if (heroHealth > 1) {
                                heroHealth -= 1
                                message = "Владимир Чепрасов атакует ледяной волной! Ты получил урон. +10 монет."
                            } else {
                                heroHealth = 3
                                message = "Босс оглушил героя! Волшебный фонарь восстановил три сердца."
                            }
                        } else {
                            bossHealth = 0; coins += 50; completed = true; screen = "final"
                        }
                    })
                    "final" -> FinalScreen(digits, hero, coins, onReplay = {
                        screen = "menu"; stageIndex = 0; steps = 0; flakes = 0
                        digits = ""; coins = 0; completed = false; puzzleOpen = false; bossHealth = 3
                        gifts = 0; giftFound = false; sideQuestDone = false
                        playerX = 2; playerY = 1
                        message = "Начни новое приключение!"
                    })
                }
                Spacer(Modifier.height(24.dp))
                Text("НОВОГОДНЯЯ МИССИЯ • 2027", color = Color(0xFF7896B0), fontSize = 10.sp, letterSpacing = 2.sp)
            }
        }
    }
}

@Composable
private fun Header(coins: Int, digits: String, gifts: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("❄️ СКАЗОЧНЫЙ МИР", color = Ice, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("НОВЫЙ ГОД 2027", color = Snow, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("🪙 $coins   🎁 $gifts", color = Gold, fontWeight = FontWeight.Bold)
            Text("🔢 ${digits.ifEmpty { "— — — —" }}", color = Ice, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WelcomeSurveyScreen(plan: String, wish: String, onPlan: (String) -> Unit, onWish: (String) -> Unit, onFinish: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎄", fontSize = 78.sp)
        Text("ПЕРЕД НАЧАЛОМ СКАЗКИ", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("Расскажи, каким ты хочешь видеть Новый год 2027. Ответы сохранятся в игре.", color = Ice, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Как ты хочешь встретить Новый год?", color = Snow, fontWeight = FontWeight.Bold)
                listOf("С семьёй", "С друзьями", "Спокойно дома", "В путешествии", "В большой компании").forEach { option ->
                    Row(Modifier.fillMaxWidth().clickable { onPlan(option) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = plan == option, onClick = { onPlan(option) })
                        Text(option, color = Snow)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Что пожелаешь себе в новом году?", color = Snow, fontWeight = FontWeight.Bold)
                listOf("Счастья и здоровья", "Любви и дружбы", "Удачи и денег", "Новых приключений", "Исполнения мечты").forEach { option ->
                    Row(Modifier.fillMaxWidth().clickable { onWish(option) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = wish == option, onClick = { onWish(option) })
                        Text(option, color = Snow)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        BigButton("❄️ СОЗДАТЬ МОЮ СКАЗКУ", onFinish)
    }
}
@Composable
private fun MenuScreen(
    newYearPlan: String, newYearWish: String, evgeshaProgress: Int, evgeshaDone: Boolean, onMiniBoss: () -> Unit, natahaProgress: Int, natahaDone: Boolean, onNataha: () -> Unit, auroraDone: Boolean, onAurora: () -> Unit, cometProgress: Int, cometDone: Boolean, onComet: () -> Unit, onStart: () -> Unit, onContinue: () -> Unit, hasProgress: Boolean,
    updateStatus: String, updateBusy: Boolean, musicOn: Boolean, onToggleMusic: () -> Unit, onCheckUpdates: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1D5875), Color(0xFF12213D), Color(0xFF5B283B))))
            .padding(vertical = 28.dp, horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🎄", fontSize = 76.sp)
                Text("СПАСИ НОВЫЙ ГОД!", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text("Четыре цифры. Четыре мира. Одно чудо.", color = Snow, textAlign = TextAlign.Center, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Text("2   ·   0   ·   2   ·   7", color = Ice, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Морозный колдун украл цифры с волшебных часов. Помоги Деду Морозу и Снегурочке вернуть праздник!",
            color = Snow, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
        Spacer(Modifier.height(22.dp))
        BigButton("✨ НАЧАТЬ ПРИКЛЮЧЕНИЕ", onStart)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onMiniBoss, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text(if (evgeshaDone) "🏆 ЕВГЕША ПОБЕЖДЁН — СЫГРАТЬ СНОВА" else "👾 МИНИ-БОСС ЕВГЕША • $evgeshaProgress/10")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onNataha, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text(if (natahaDone) "🏆 НАТАХА ПОБЕЖДЕНА — СЫГРАТЬ СНОВА" else "🍹 МИНИ-БОСС НАТАХА • $natahaProgress/8")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onAurora, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text(if (auroraDone) "🌌 ПОЛЯРНАЯ ПАМЯТЬ • СЫГРАТЬ ЕЩЁ" else "🌌 ТАЙНА СЕВЕРНОГО СИЯНИЯ • +200 МОНЕТ")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onComet, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text(if (cometDone) "🌠 ПОЛЯРНАЯ КОМЕТА • ПОВТОРИТЬ ЗАБЕГ" else "🌠 ПОГОНЯ ЗА ПОЛЯРНОЙ КОМЕТОЙ • $cometProgress/5")
        }
        if (hasProgress) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("▶ ПРОДОЛЖИТЬ") }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onToggleMusic, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text(if (musicOn) "🔊 МУЗЫКА ВКЛЮЧЕНА" else "🔇 МУЗЫКА ВЫКЛЮЧЕНА")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onCheckUpdates, enabled = !updateBusy,
            modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text(if (updateBusy) "ПРОВЕРЯЮ…" else "🔄 ПРОВЕРИТЬ ОБНОВЛЕНИЯ")
        }
        Text(updateStatus, color = Ice, fontSize = 11.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17344B)), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ТВОЁ НОВОГОДНЕЕ НАСТРОЕНИЕ", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Ты хочешь встретить праздник: $newYearPlan. Твоё пожелание: $newYearWish.", color = Snow, textAlign = TextAlign.Center, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text("🎵 ПЕСЕНКА СНЕЖНОЙ НОЧИ", color = Ice, fontWeight = FontWeight.Bold)
                Text("Снег кружится за окном,\nЗвёзды светят серебром.\nЗажигай огни скорей —\nСтанет мир ещё добрей!\n\nНовый год, скорее к нам,\nСчастье каждому домам!", color = Snow, textAlign = TextAlign.Center, lineHeight = 20.sp, fontSize = 13.sp)
                Text("Слова песни отображаются как караоке под мелодию.", color = Ice, fontSize = 10.sp, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeatureChip("🧩 Загадки"); FeatureChip("🎁 Секреты"); FeatureChip("❄️ 4 мира")
        }
        Spacer(Modifier.height(22.dp))
        Text("ТВОЯ КОМАНДА", color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text("🎅   👸   ⛄   🐰   🦊", fontSize = 35.sp)
    }
}

@Composable
private fun HeroScreen(selected: String, onSelect: (String) -> Unit, onBegin: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ВЫБЕРИ ГЕРОЯ", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("Кто отправится спасать праздник?", color = Ice, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        listOf("Дед Мороз" to "🎅", "Снегурочка" to "👸", "Снеговик" to "⛄", "Зайчик" to "🐰").forEach { (name, emoji) ->
            val active = selected == name
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp))
                .background(if (active) Color(0xFF24506A) else Panel)
                .border(if (active) 2.dp else 1.dp, if (active) Gold else Color(0xFF28445D), RoundedCornerShape(18.dp))
                .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 34.sp)
                Text(name, Modifier.weight(1f).padding(start = 14.dp), color = Snow, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                RadioButton(selected = active, onClick = { onSelect(name) })
            }
        }
        Spacer(Modifier.height(18.dp))
        BigButton("❄️ В ПУТЬ!", onBegin)
    }
}

@Composable
private fun GameScreen(
    stage: Stage, hero: String, stageIndex: Int, steps: Int, flakes: Int, digits: String,
    message: String, puzzleOpen: Boolean, giftFound: Boolean, sideQuestDone: Boolean, onSideQuest: () -> Unit, playerX: Int, playerY: Int,
    onPositionChange: (Int, Int) -> Unit, onMove: (String) -> Unit,
    onSearch: (Boolean, Boolean) -> Unit, onAnswer: (Int) -> Unit, onMenu: () -> Unit
) {
    val targetCells = when (stageIndex) {
        0 -> listOf(0 to 0, 4 to 1, 2 to 2)
        1 -> listOf(4 to 0, 0 to 2, 2 to 1)
        2 -> listOf(1 to 0, 4 to 2, 0 to 1)
        else -> listOf(3 to 0, 0 to 2, 4 to 2)
    }
    val scenery = when (stageIndex) {
        0 -> listOf("🏠", "🌲", "🎁", "⛄")
        1 -> listOf("🧊", "🏰", "💎", "❄️")
        2 -> listOf("🌲", "🍄", "🦊", "✨")
        else -> listOf("🕰️", "⚙️", "🔮", "🧙")
    }
    val target = targetCells.getOrNull(flakes)
    val giftCell = when (stageIndex) {
        0 -> 2 to 0
        1 -> 2 to 2
        2 -> 3 to 1
        else -> 1 to 1
    }
    fun movePlayer(direction: String) {
        var nextX = playerX
        var nextY = playerY
        when (direction) {
            "up" -> nextY = (nextY - 1).coerceAtLeast(0)
            "down" -> nextY = (nextY + 1).coerceAtMost(2)
            "left" -> nextX = (nextX - 1).coerceAtLeast(0)
            "right" -> nextX = (nextX + 1).coerceAtMost(4)
        }
        onPositionChange(nextX, nextY)
        onMove(direction)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("МИР ${stageIndex + 1}/4", color = Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onMenu) { Text("В МЕНЮ") }
        }
        Text(stage.title, color = Snow, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text(stage.place, color = Ice, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.graphicsLayer(rotationX = 9f, rotationZ = -1.5f, cameraDistance = 24f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF102A43)),
            shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("КАРТА ЛОКАЦИИ • СНЕЖИНКА ${(flakes + 1).coerceAtMost(3)} ИЗ 3", color = Ice,
                    fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                repeat(3) { y ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(5) { x ->
                            val isPlayer = playerX == x && playerY == y
                            val isTarget = target == (x to y)
                            val isGift = !giftFound && giftCell == (x to y)
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(9.dp))
                                .background(if (isPlayer) Color(0xFF286080) else Color(0xFF18344D)),
                                contentAlignment = Alignment.Center) {
                                Text(when {
                                    isPlayer -> when (hero) {
                                        "Снегурочка" -> "👸"
                                        "Снеговик" -> "⛄"
                                        "Зайчик" -> "🐰"
                                        else -> "🎅"
                                    }
                                    isTarget -> "✨"
                                    isGift -> "🎁"
                                    else -> scenery[(x * 3 + y + stageIndex) % scenery.size]
                                }, fontSize = 20.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Text("Герой перемещается по клеткам. Снежинки мерцают ✨", color = Snow, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stage.description, color = Snow, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("СНЕЖИНКИ", color = Ice, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text("$flakes / 3", color = Gold, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { index ->
                        Box(Modifier.weight(1f).height(9.dp).clip(CircleShape)
                            .background(if (index < flakes) Ice else Color(0xFF294057)))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("🔢 Найденные цифры: ${digits.ifEmpty { "пока нет" }}", color = Snow, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("УПРАВЛЕНИЕ", color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MoveButton("▲", onClick = { movePlayer("up") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoveButton("◀", onClick = { movePlayer("left") })
                MoveButton("▼", onClick = { movePlayer("down") })
                MoveButton("▶", onClick = { movePlayer("right") })
            }
        }
        Text("Шагов по локации: $steps (нужно 3)", color = Color(0xFF9FB7CC), fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onSideQuest, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text(if (sideQuestDone) "✓ ПОБОЧНЫЙ КВЕСТ ВЫПОЛНЕН" else "🧭 ПОБОЧНЫЙ КВЕСТ ХРАНИТЕЛЯ")
        }
        Spacer(Modifier.height(10.dp))
        BigButton(if (flakes < 3) "🔍 ИСКАТЬ ЗДЕСЬ" else "🧩 ОТВЕТИТЬ НА ЗАГАДКУ", {
            onSearch(target == (playerX to playerY), !giftFound && giftCell == (playerX to playerY))
        })
        Spacer(Modifier.height(10.dp))
        Text(message, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF17364D)).padding(12.dp),
            color = Ice, textAlign = TextAlign.Center, fontSize = 13.sp)
        if (puzzleOpen) {
            Spacer(Modifier.height(14.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF263B4F)), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ЗАГАДКА ХРАНИТЕЛЯ", color = Gold, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    Text(stage.question, color = Snow, fontSize = 17.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    stage.answers.forEachIndexed { index, answer ->
                        OutlinedButton(onClick = { onAnswer(index) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(answer, color = Snow)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StageComplete(stageIndex: Int, digits: String, coins: Int, onNext: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎉", fontSize = 76.sp)
        Text("МИР СПАСЁН!", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Text("Ты нашёл цифру ${stages[stageIndex].digit}!", color = Snow, fontSize = 18.sp)
        Text(stages[stageIndex].reward, color = Ice, fontSize = 15.sp)
        Spacer(Modifier.height(20.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ТВОЙ ПРОГРЕСС", color = Gold, fontWeight = FontWeight.Bold)
                Text(digits.padEnd(4, '•').toList().joinToString("   "), color = Ice, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Монеты: $coins", color = Snow)
            }
        }
        Spacer(Modifier.height(24.dp))
        BigButton("➡ СЛЕДУЮЩИЙ МИР", onNext)
    }
}

@Composable
private fun BossScreen(health: Int, heroHealth: Int, message: String, onHit: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("⚔️ ФИНАЛЬНОЕ СРАЖЕНИЕ", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text("👹", fontSize = 112.sp)
        Text("ВЛАДИМИР ЧЕПРАСОВ", color = Color(0xFFFF8A80), fontSize = 21.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("БОЛЬШОЙ ЛЕДЯНОЙ БОСС", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("Вымышленный сказочный противник: наступает и атакует ледяными волнами!", color = Ice, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { index ->
                Box(Modifier.weight(1f).height(12.dp).clip(CircleShape)
                    .background(if (index < health) Color(0xFF68C8E8) else Color(0xFF294057)))
            }
        }
        Text("❤️ ТВОЁ ЗДОРОВЬЕ: $heroHealth / 3", color = Snow, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) { index ->
                Box(Modifier.weight(1f).height(12.dp).clip(CircleShape)
                    .background(if (index < heroHealth) Color(0xFFE86B75) else Color(0xFF294057)))
            }
        }
        Text("💀 ЗДОРОВЬЕ БОССА: $health / 3", color = Gold, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text("Каждый снежок ослабляет босса, но он отвечает атакой. У тебя три сердца!", color = Snow, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(message, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF17364D)).padding(12.dp), color = Ice, textAlign = TextAlign.Center, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        BigButton("❄️ АТАКОВАТЬ ВОЛШЕБНЫМ СНЕЖКОМ", onHit)
    }
}


@Composable
private fun EvgeshaScreen(
    progress: Int, hearts: Int, done: Boolean, message: String,
    onAnswer: (Boolean) -> Unit, onRestart: () -> Unit, onBack: () -> Unit
) {
    val examples = listOf(2 to 7, 3 to 6, 4 to 8, 5 to 7, 6 to 6, 7 to 8, 8 to 9, 9 to 4, 7 to 7, 12 to 3)
    val (a, b) = examples[progress.coerceIn(0, 9)]
    val answer = a * b
    val options = listOf(answer, answer + (if (answer % 2 == 0) 2 else 3), answer - (if (answer % 2 == 0) 4 else 2)).distinct()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("👾 МИНИ-БОСС", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("ЕВГЕША", color = Color(0xFFFF8A80), fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text("😈", fontSize = 100.sp)
        Text("Евгеша закрыл проход! Реши 10 примеров из таблицы умножения, чтобы победить его.", color = Snow, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text("ПРОГРЕСС: $progress / 10", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0xFF294057))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress / 10f).background(Ice))
        }
        Text("❤️".repeat(hearts) + "🖤".repeat(3 - hearts), fontSize = 24.sp)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (done || progress >= 10) {
                    Text("🏆 ЕВГЕША ПОБЕЖДЁН!", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text("Все 10 примеров решены! Бонус получен.", color = Snow, textAlign = TextAlign.Center)
                    BigButton("🔁 ПРОЙТИ ЕЩЁ РАЗ", onRestart)
                } else {
                    Text("ПРИМЕР ${progress + 1} ИЗ 10", color = Ice, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text("$a × $b = ?", color = Snow, fontSize = 38.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(12.dp))
                    options.forEach { value ->
                        OutlinedButton(onClick = { onAnswer(value == answer) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(value.toString(), color = Snow, fontSize = 18.sp)
                        }
                    }
                }
                Text(message, color = Ice, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("За правильный ответ: +10 монет. За победу над Евгешей: +100 бонусных монет.", color = Gold, textAlign = TextAlign.Center, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("← В ГЛАВНОЕ МЕНЮ") }
    }
}

@Composable
private fun NatahaScreen(
    progress: Int, hearts: Int, done: Boolean, message: String,
    onAnswer: (Boolean) -> Unit, onRestart: () -> Unit, onBack: () -> Unit
) {
    val questions = listOf(
        Triple("Что быстрее всего помогает протрезветь?", listOf("Кофе", "Холодный душ", "Только время"), 2),
        Triple("Можно ли садиться за руль после алкоголя?", listOf("Нет, нельзя", "Если ехать медленно", "Если выпить кофе"), 0),
        Triple("Правда ли, что энергетик отменяет опьянение?", listOf("Да", "Нет, он не устраняет опьянение", "Только ночью"), 1),
        Triple("Что безопаснее выбрать на новогодней вечеринке?", listOf("Безалкогольный коктейль", "Смешивать напитки", "Пить на спор"), 0),
        Triple("Можно ли смешивать алкоголь с лекарствами без консультации?", listOf("Да, всегда", "Нет, это может быть опасно", "Только немного"), 1),
        Triple("Что делать, если человеку очень плохо после алкоголя?", listOf("Оставить одного", "Дать ещё выпить", "Позвать экстренную помощь и не оставлять одного"), 2),
        Triple("Помогает ли вода мгновенно вывести алкоголь из организма?", listOf("Нет, она не ускоряет выведение", "Да, за минуту", "Только газировка"), 0),
        Triple("Какой тост подходит для весёлого праздника?", listOf("Кто больше выпьет", "За здоровье и хорошее настроение — с любым напитком", "Пить обязательно всем"), 1)
    )
    val q = questions[progress.coerceIn(0, 7)]
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🍹 НОВОГОДНИЙ МИНИ-БОСС", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text("НАТАХА", color = Color(0xFFFF8A80), fontSize = 31.sp, fontWeight = FontWeight.Black)
        Text("🥂", fontSize = 92.sp)
        Text("Натаха — королева праздничных загадок. Она любит весёлые вечеринки, но пропустит тебя только если отличишь мифы от фактов и выберешь безопасные решения.", color = Snow, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text("ПРОГРЕСС: $progress / 8", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0xFF294057))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress / 8f).background(Ice))
        }
        Text("❤️".repeat(hearts) + "🖤".repeat(3 - hearts), fontSize = 24.sp)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (done || progress >= 8) {
                    Text("🏆 НАТАХА ПОБЕЖДЕНА!", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text("Ты прошёл все вопросы и получил награду. Праздник продолжается!", color = Snow, textAlign = TextAlign.Center)
                    BigButton("🔁 ПРОЙТИ ЕЩЁ РАЗ", onRestart)
                } else {
                    Text("ВОПРОС ${progress + 1} ИЗ 8", color = Ice, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(q.first, color = Snow, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    q.second.forEachIndexed { index, answer ->
                        OutlinedButton(onClick = { onAnswer(index == q.third) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(answer, color = Snow, textAlign = TextAlign.Center)
                        }
                    }
                }
                Text(message, color = Ice, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Награда: +15 монет за ответ и +150 за полную победу. Вопросы — про мифы, безопасность и безалкогольные варианты.", color = Gold, textAlign = TextAlign.Center, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("← В ГЛАВНОЕ МЕНЮ") }
    }
}



@Composable
private fun CometChaseScreen(
    progress: Int, hearts: Int, done: Boolean, message: String,
    onChoose: (Boolean) -> Unit, onRestart: () -> Unit, onBack: () -> Unit
) {
    val routes = listOf(
        listOf("🌉 Ледяной мост", "🌨️ Снежный тоннель"),
        listOf("🧊 Кристальная тропа", "🌲 Лесной обход"),
        listOf("✨ Светящийся склон", "🕳️ Тёмная пещера"),
        listOf("🎄 Дорога огней", "🌬️ Ветровой перевал"),
        listOf("🌌 Радужный портал", "❄️ Замёрзшее озеро")
    )
    val safeChoices = listOf(0, 1, 0, 1, 0)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🌠 ПОГОНЯ ЗА ПОЛЯРНОЙ КОМЕТОЙ", color = Gold, fontSize = 21.sp,
            fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("ЭКСТРЕННАЯ МИССИЯ • 5 ИСКР", color = Ice, fontSize = 12.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌌", fontSize = 72.sp)
                Text("Комета падает за ледяные горы! Собери пять её осколков, выбирая верные маршруты. У тебя три сердца.",
                    color = Snow, textAlign = TextAlign.Center, lineHeight = 22.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ИСКРЫ: $progress/5", color = Gold, fontWeight = FontWeight.Bold)
                    Text("❤️ $hearts", color = Color(0xFFFF8293), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(5) { index ->
                        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (index < progress) Gold else Color(0xFF29465D)))
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(message, color = Ice, textAlign = TextAlign.Center, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        if (progress >= 5) {
            Text("🏆 КОМЕТА СПАСЕНА!", color = Gold, fontSize = 25.sp,
                fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(if (done) "Ты снова прошёл погоню! Бонус за первую победу уже получен."
                else "Все пять искр снова сияют! +250 монет за спасение Полярной кометы.",
                color = Snow, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            BigButton("🔁 НОВЫЙ ЗАБЕГ", onRestart)
        } else {
            Text("ВЫБЕРИ МАРШРУТ ${progress + 1}", color = Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            routes[progress].forEachIndexed { index, route ->
                BigButton(route) { onChoose(index == safeChoices[progress]) }
                Spacer(Modifier.height(8.dp))
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("← В ГЛАВНОЕ МЕНЮ")
        }
    }
}

@Composable
private fun AuroraMemoryScreen(
    rewardClaimed: Boolean,
    onWin: () -> Unit,
    onBack: () -> Unit
) {
    val roundKey = rememberSaveable { mutableIntStateOf(0) }
    val cards = remember(roundKey.intValue) {
        listOf("🦊", "🎄", "🎁", "⭐", "🦊", "🎄", "🎁", "⭐").shuffled()
    }
    val matched = remember(roundKey.intValue) { mutableStateListOf<Int>() }
    var first by remember(roundKey.intValue) { mutableIntStateOf(-1) }
    var second by remember(roundKey.intValue) { mutableIntStateOf(-1) }
    var moves by remember(roundKey.intValue) { mutableIntStateOf(0) }
    var locked by remember(roundKey.intValue) { mutableStateOf(false) }

    LaunchedEffect(second, roundKey.intValue) {
        if (second >= 0) {
            locked = true
            delay(700)
            if (cards[first] == cards[second]) {
                if (first !in matched) matched.add(first)
                if (second !in matched) matched.add(second)
            }
            first = -1
            second = -1
            locked = false
        }
    }
    LaunchedEffect(matched.size) {
        if (matched.size == cards.size) onWin()
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🌌 СЕКРЕТ СЕВЕРНОГО СИЯНИЯ", color = Gold, fontSize = 21.sp,
            fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("Полярная память", color = Ice, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("Хранитель спрятал 4 пары магических символов. Открывай по две карточки и найди все совпадения!",
            color = Snow, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ХОДЫ: $moves", color = Gold, fontWeight = FontWeight.Bold)
            Text("ПАРЫ: ${matched.size / 2}/4", color = Ice, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(4) { col ->
                            val index = row * 4 + col
                            val isOpen = index in matched || index == first || index == second
                            OutlinedButton(
                                onClick = {
                                    if (!locked && index !in matched && index != first && second < 0) {
                                        if (first < 0) first = index
                                        else { second = index; moves += 1 }
                                    }
                                },
                                enabled = !locked && index !in matched && index != first && second < 0,
                                modifier = Modifier.weight(1f).aspectRatio(0.82f),
                                contentPadding = PaddingValues(0.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (isOpen) cards[index] else "❄️",
                                    fontSize = 27.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (matched.size == cards.size) {
            Text("🏆 СИЯНИЕ ВОЗВРАЩЕНО!", color = Gold, fontSize = 23.sp,
                fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(
                if (rewardClaimed) "Ты снова собрал все пары! Награда за это испытание уже была получена."
                else "Все 4 пары найдены! Ты получил 200 монет и открыл тайну полярного сияния!",
                color = Snow, textAlign = TextAlign.Center
            )
            BigButton("🔁 СЫГРАТЬ ЕЩЁ РАЗ", {
                roundKey.intValue += 1
            })
        } else {
            Text("Подсказка: одинаковые символы прячутся в разных местах. Не торопись!",
                color = Ice, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("← В ГЛАВНОЕ МЕНЮ")
        }
    }
}

@Composable
private fun FinalScreen(digits: String, hero: String, coins: Int, onReplay: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎆", fontSize = 76.sp)
        Text("ТЫ СПАС НОВЫЙ ГОД!", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("Владимир Чепрасов побеждён! Волшебные часы снова идут!", color = Snow, fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF245C70), Color(0xFF42294D))))
            .padding(vertical = 30.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ВОЛШЕБНЫЕ ЧАСЫ", color = Ice, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("2027", color = Gold, fontSize = 66.sp, fontWeight = FontWeight.Black)
                Text("✨ 🎄 ✨", fontSize = 32.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Герой: $hero", color = Snow)
        Text("Собрано цифр: ${digits.length}/4  •  Монеты: $coins", color = Ice)
        Spacer(Modifier.height(24.dp))
        BigButton("🔄 ИГРАТЬ ЕЩЁ РАЗ", onReplay)
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(17.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD166), contentColor = Color(0xFF172438))) {
        Text(label, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}

@Composable
private fun MoveButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.size(width = 76.dp, height = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B4560), contentColor = Snow),
        contentPadding = PaddingValues(0.dp)) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FeatureChip(label: String) {
    Text(label, Modifier.clip(CircleShape).background(Color(0xFF17364D))
        .padding(horizontal = 12.dp, vertical = 8.dp), color = Ice, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}



private fun createMissionMusicTrack(theme: Int): AudioTrack {
    val sampleRate = 22050
    val melodies = listOf(
        doubleArrayOf(659.25,783.99,880.0,1046.50,987.77,880.0,783.99,659.25,587.33,659.25,783.99,880.0,783.99,659.25,587.33,523.25,659.25,783.99,987.77,1046.50,987.77,880.0,783.99,659.25),
        doubleArrayOf(523.25,622.25,698.46,783.99,698.46,622.25,523.25,466.16,523.25,587.33,698.46,783.99,880.0,783.99,698.46,622.25,587.33,523.25,466.16,523.25,622.25,698.46,622.25,523.25),
        doubleArrayOf(587.33,698.46,783.99,880.0,783.99,698.46,659.25,587.33,523.25,587.33,659.25,783.99,880.0,987.77,880.0,783.99,698.46,783.99,880.0,1046.50,987.77,880.0,783.99,698.46),
        doubleArrayOf(392.0,523.25,659.25,783.99,698.46,659.25,523.25,392.0,440.0,587.33,698.46,880.0,783.99,698.46,587.33,440.0,523.25,659.25,783.99,987.77,880.0,783.99,659.25,523.25),
        doubleArrayOf(220.0,261.63,329.63,392.0,349.23,329.63,261.63,220.0,246.94,293.66,369.99,440.0,392.0,369.99,293.66,246.94,261.63,329.63,392.0,493.88,440.0,392.0,329.63,261.63),
        doubleArrayOf(659.25,659.25,783.99,659.25,880.0,783.99,587.33,587.33,698.46,587.33,783.99,698.46,523.25,659.25,783.99,880.0,783.99,659.25,587.33,523.25,659.25,783.99,659.25,523.25),
        doubleArrayOf(523.25,659.25,783.99,698.46,659.25,523.25,587.33,698.46,880.0,783.99,698.46,587.33,523.25,659.25,783.99,987.77,880.0,783.99,698.46,659.25,587.33,523.25,659.25,783.99),
        doubleArrayOf(783.99,987.77,1174.66,1046.50,987.77,880.0,783.99,698.46,659.25,783.99,987.77,1046.50,1174.66,1318.51,1174.66,1046.50,987.77,880.0,783.99,880.0,987.77,1174.66,1046.50,987.77),
        doubleArrayOf(523.25,659.25,783.99,987.77,1046.50,987.77,880.0,783.99,659.25,783.99,987.77,1174.66,1318.51,1174.66,1046.50,987.77,783.99,880.0,987.77,1174.66,1318.51,1567.98,1318.51,1174.66),
        doubleArrayOf(523.25,659.25,783.99,880.0,783.99,659.25,587.33,523.25,587.33,698.46,880.0,987.77,880.0,783.99,698.46,587.33,659.25,783.99,987.77,1046.50,987.77,880.0,783.99,659.25)
    )
    val notes = melodies[theme.coerceIn(0, melodies.lastIndex)]
    val noteSamples = sampleRate / if (theme == 8) 5 else 3
    val pcm = ShortArray(notes.size * noteSamples)
    notes.forEachIndexed { index, frequency ->
        for (i in 0 until noteSamples) {
            val envelope = minOf(1.0, i / 300.0, (noteSamples - i) / 850.0).coerceAtLeast(0.0)
            val t = i.toDouble() / sampleRate
            val wave = (sin(2.0 * PI * frequency * t) * 0.72 +
                sin(2.0 * PI * (frequency / 2.0) * t) * 0.22 +
                sin(2.0 * PI * (frequency * 2.0) * t) * 0.08) * envelope
            pcm[index * noteSamples + i] = (wave * 4600).toInt().toShort()
        }
    }
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(pcm.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC).build()
    track.write(pcm, 0, pcm.size)
    track.setLoopPoints(0, pcm.size, -1)
    track.setVolume(0.28f)
    return track
}

private data class SideRiddle(val story: String, val question: String, val answers: List<String>, val correct: Int)

private val sideRiddles = listOf(
    listOf(
        SideRiddle("Снеговик потерял нос в сугробе.", "Что обычно служит снеговику носом?", listOf("Морковь", "Ключ", "Шишка"), 0),
        SideRiddle("Эльф просит помочь украсить площадь.", "Что зажигают в полночь в небе?", listOf("Фонари", "Фейерверк", "Свечи на торте"), 1),
        SideRiddle("Старый почтальон ищет адрес мастерской.", "Кто доставляет подарки в новогоднюю ночь?", listOf("Почтальон", "Дед Мороз", "Пингвин"), 1)
    ),
    listOf(
        SideRiddle("Ледяная сова охраняет проход.", "Из чего состоит лёд?", listOf("Из замёрзшей воды", "Из песка", "Из дыма"), 0),
        SideRiddle("Зеркальный зал погас.", "Какой источник света не требует электричества?", listOf("Солнце", "Телевизор", "Роутер"), 0),
        SideRiddle("Принцесса ищет самый тёплый подарок.", "Что лучше всего согревает зимой?", listOf("Ледяной куб", "Шерстяной шарф", "Снежок"), 1)
    ),
    listOf(
        SideRiddle("Заяц услышал странный стук у дерева.", "Какое дерево сбрасывает иголки каждую осень?", listOf("Ель", "Сосна", "Лиственница"), 2),
        SideRiddle("Лесной дух загадал вопрос.", "Какое животное спит зимой в берлоге?", listOf("Медведь", "Лиса", "Белка"), 0),
        SideRiddle("Светлячки потеряли дорогу.", "Что помогает найти север ночью?", listOf("Компас", "Полярная звезда", "Ракушка"), 1)
    ),
    listOf(
        SideRiddle("Часовщик перепутал стрелки.", "Сколько минут в одном часе?", listOf("30", "60", "100"), 1),
        SideRiddle("Механизм остановился.", "Что показывает время?", listOf("Термометр", "Барометр", "Часы"), 2),
        SideRiddle("Последняя дверь заперта числовым кодом.", "Какое число идёт после 2026?", listOf("2025", "2027", "2030"), 1)
    )
)

@Composable
private fun SideQuestScreen(stageIndex: Int, alreadyDone: Boolean, onComplete: () -> Unit, onBack: () -> Unit) {
    var questionIndex by rememberSaveable(stageIndex) { mutableIntStateOf(0) }
    var feedback by rememberSaveable(stageIndex) { mutableStateOf("Помоги жителям локации и получи 50 монет!") }
    val riddles = sideRiddles[stageIndex.coerceIn(0, sideRiddles.lastIndex)]
    val riddle = riddles[questionIndex.coerceIn(0, riddles.lastIndex)]
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🧭 ПОБОЧНОЕ ПРИКЛЮЧЕНИЕ", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("Задание " + (questionIndex + 1) + " из 3", color = Ice, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Text(listOf("⛄", "🦉", "🦊", "🧙")[stageIndex], fontSize = 76.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (alreadyDone) "ЗАДАНИЕ УЖЕ ВЫПОЛНЕНО" else riddle.story, color = Ice, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(if (alreadyDone) "Житель благодарит тебя за помощь!" else riddle.question, color = Snow, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                if (!alreadyDone) riddle.answers.forEachIndexed { index, answer ->
                    OutlinedButton(onClick = {
                        if (index == riddle.correct) {
                            if (questionIndex == riddles.lastIndex) onComplete()
                            else { questionIndex += 1; feedback = "Верно! Следующее испытание ждёт тебя." }
                        } else feedback = "Не угадал! Подумай ещё и попробуй снова."
                    }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(answer, color = Snow) }
                }
                Text(if (alreadyDone) "Награда уже получена: 50 монет." else feedback, color = Gold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        BigButton("ВЕРНУТЬСЯ К КАРТЕ", onBack)
    }
}

private suspend fun checkForGameUpdate(context: Context): String = withContext(Dispatchers.IO) {
    val api = URL("https://api.github.com/repos/stevenquestore-lgtm/-/releases/latest")
    val connection = (api.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "NewYear2027-Android")
    }
    val release = try {
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException("GitHub ответил кодом ${connection.responseCode}")
        }
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }

    val tag = release.optString("tag_name").removePrefix("v")
    if (tag.isBlank()) throw IllegalStateException("В релизе не указана версия")
    if (tag == APP_VERSION) return@withContext "У тебя последняя версия — $APP_VERSION 🎄"
    val assets = release.optJSONArray("assets") ?: throw IllegalStateException("В релизе нет APK")
    var downloadUrl: String? = null
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        if (asset.optString("name") == "app-release.apk") {
            downloadUrl = asset.optString("browser_download_url")
            break
        }
    }
    val apkUrl = downloadUrl ?: throw IllegalStateException("В релизе не найден app-release.apk")
    val apkFile = File(context.cacheDir, "newyear2027-update.apk")
    val apkConnection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 60000
        setRequestProperty("User-Agent", "NewYear2027-Android")
    }
    try {
        if (apkConnection.responseCode !in 200..299) throw IllegalStateException("Не удалось скачать APK")
        apkConnection.inputStream.use { input -> apkFile.outputStream().use { output -> input.copyTo(output) } }
    } finally {
        apkConnection.disconnect()
    }

    withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"))
            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            "APK версии $tag скачан. Разреши установку для этого приложения, вернись в игру и нажми проверку ещё раз."
        } else {
            val uri = FileProvider.getUriForFile(context,
                "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            "Обновление $tag скачано. Открыл установщик Android."
        }
    }
}
