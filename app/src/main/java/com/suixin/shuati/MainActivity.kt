package com.suixin.shuati

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Xml
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.json.JSONArray
import java.util.zip.ZipInputStream

data class Question(
    val id: Long, val chapter: String, val stem: String,
    val options: List<String>, val answer: Int, val explanation: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { QuizApp(this) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizApp(context: Context) {
    val scope = rememberCoroutineScope()
    var questions by remember { mutableStateOf(loadBundledQuestions(context)) }
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var solved by remember { mutableStateOf(false) }
    var bookName by remember { mutableStateOf("示例题库") }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val imported = withContext(Dispatchers.IO) { readDocx(context, uri) }
                if (imported.isNotEmpty()) {
                    questions = imported
                    index = 0; selected = -1; wrongCount = 0; correctCount = 0
                    solved = false; feedback = ""
                    bookName = "已导入题库（${imported.size}题）"
                } else feedback = "没有识别到题目，请检查 Word 格式。"
            } catch (e: Exception) { feedback = "导入失败：${e.message}" }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("随心刷题") }, actions = {
            TextButton(onClick = { importer.launch(arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document")) }) {
                Text("导入 Word")
            }
        })
    }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Text(bookName, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("答对 $correctCount")
                Text("答错 $wrongCount")
                Text("${if (questions.isEmpty()) 0 else index + 1}/${questions.size}")
            }
            LinearProgressIndicator(
                progress = { if (questions.isEmpty()) 0f else (index + 1).toFloat() / questions.size },
                modifier = Modifier.fillMaxWidth()
            )
            val q = questions.getOrNull(index)
            if (q == null) {
                Text("当前没有题目")
            } else {
                Text(q.chapter, color = MaterialTheme.colorScheme.primary)
                Text(q.stem, style = MaterialTheme.typography.titleLarge)
                q.options.forEachIndexed { i, option ->
                    val isCorrect = i == q.answer
                    val isSelected = selected == i
                    val colors = when {
                        solved && isCorrect -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                        isSelected && !solved -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                        else -> ButtonDefaults.buttonColors()
                    }
                    Button(
                        onClick = {
                            if (!solved) {
                                selected = i
                                if (i == q.answer) {
                                    correctCount++
                                    solved = true
                                    feedback = "回答正确！"
                                } else {
                                    wrongCount++
                                    feedback = "回答错误，请重新选择。你可以继续修改答案。"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = colors
                    ) { Text("${'A' + i}. $option") }
                }
                if (feedback.isNotBlank()) Text(feedback, color = if (solved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                if (solved) {
                    Card {
                        Column(Modifier.padding(14.dp)) {
                            Text("正确答案：${'A' + q.answer}", style = MaterialTheme.typography.titleMedium)
                            Text(q.explanation.ifBlank { "暂无解析" })
                        }
                    }
                    Button(
                        onClick = {
                            index = (index + 1) % questions.size
                            selected = -1; solved = false; feedback = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("下一题") }
                } else if (selected >= 0) {
                    OutlinedButton(onClick = { selected = -1; feedback = "" }, modifier = Modifier.fillMaxWidth()) {
                        Text("清除选择")
                    }
                }
            }
            if (feedback.startsWith("导入") || feedback.startsWith("没有") ) Text(feedback)
            Text("当前 MVP：支持基础 DOCX 正文格式导入和即时纠错。")
        }
    }
}

fun readDocx(context: Context, uri: Uri): List<Question> {
    val input = context.contentResolver.openInputStream(uri) ?: error("无法打开文件")
    val paragraphs = mutableListOf<String>()
    ZipInputStream(input).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            if (entry.name == "word/document.xml") {
                val parser = Xml.newPullParser()
                parser.setInput(zip, "UTF-8")
                val para = StringBuilder()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> if (parser.name == "p") para.clear()
                        XmlPullParser.TEXT -> para.append(parser.text)
                        XmlPullParser.END_TAG -> if (parser.name == "p") {
                            para.toString().trim().takeIf { it.isNotEmpty() }?.let(paragraphs::add)
                        }
                    }
                    event = parser.next()
                }
                break
            }
            entry = zip.nextEntry
        }
    }
    return parseParagraphs(paragraphs)
}

fun parseParagraphs(lines: List<String>): List<Question> {
    val result = mutableListOf<Question>()
    var chapter = "单词"
    var stem = ""
    val options = mutableListOf<String>()
    var answer = -1
    var explanation = ""
    fun flush() {
        if (stem.isNotBlank() && options.size >= 2 && answer in options.indices) {
            result.add(Question(result.size + 1L, chapter, stem, options.toList(), answer, explanation))
        }
        stem = ""; options.clear(); answer = -1; explanation = ""
    }
    val questionPattern = Regex("""^\s*\d+[、.．)]\s*(.+)$""")
    val optionPattern = Regex("""^\s*([A-HＡ-Ｈ])[、.．)：:）)]\s*(.+)$""")
    for (raw in lines) {
        val line = raw.trim()
        val chapterLabel = Regex("""^章节\s*[：:]\s*(.+)$""").find(line)
        if (chapterLabel != null) { chapter = chapterLabel.groupValues[1].trim(); continue }
        if (Regex("""第.{1,12}[章节部分].*""").matches(line)) {
            flush(); chapter = line; continue
        }
        val qm = questionPattern.find(line)
        val om = optionPattern.find(line)
        when {
            line.startsWith("答案") || line.startsWith("参考答案") -> {
                val value = line.substringAfter("：", line.substringAfter(":")).trim().uppercase()
                answer = value.firstOrNull()?.let { it - 'A' } ?: -1
            }
            line.startsWith("解析") || line.startsWith("解答") ->
                explanation = line.substringAfter("：", line.substringAfter(":")).trim()
            om != null -> options.add(om.groupValues[2])
            qm != null -> { flush(); stem = qm.groupValues[1] }
            stem.isBlank() && line.isNotBlank() -> chapter = line
            stem.isNotBlank() -> stem += "\n$line"
        }
    }
    flush()
    return result
}


fun loadBundledQuestions(context: Context): List<Question> {
    return try {
        val text = context.assets.open("question_bank.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val array = JSONArray(text)
        (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            val opts = obj.getJSONArray("options")
            Question(
                obj.getLong("id"), obj.getString("chapter"), obj.getString("stem"),
                (0 until opts.length()).map { opts.getString(it) },
                obj.getInt("answer"), obj.optString("explanation", "")
            )
        }
    } catch (_: Exception) { sampleQuestions() }
}

fun sampleQuestions() = listOf(
    Question(1, "混凝土结构设计", "适筋梁破坏时，以下哪项描述正确？",
        listOf("受压区混凝土先破坏", "受拉钢筋先屈服", "受拉钢筋突然拉断", "混凝土和钢筋同时破坏"),
        1, "适筋梁破坏时，受拉钢筋先达到屈服，随后受压区混凝土压碎，具有较好的延性。"),
    Question(2, "混凝土结构设计", "钢筋混凝土梁中的纵向受力钢筋主要承担什么作用？",
        listOf("承担弯矩产生的拉力", "仅承担剪力", "仅用于防止收缩", "只承担自重"),
        0, "纵向受力钢筋主要承担弯矩引起的拉力。")
)
