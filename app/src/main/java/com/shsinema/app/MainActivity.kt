package com.shsinema.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Gold = Color(0xFFFFC21A)
private val BgTop = Color(0xFF0C1030)
private val BgBottom = Color(0xFF040408)
private val SidebarBg = Color(0xFF080B1E)
private val CardBg = Color(0xFF151A36)
private const val ALL_KEY = "__all__"

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    onPrimary = Color.Black,
                    background = BgBottom,
                    surface = BgTop,
                )
            ) {
                Root(vm, onPlay = ::play)
            }
        }
    }

    private fun play(movie: Movie) {
        startActivity(
            Intent(this, PlayerActivity::class.java)
                .putExtra(PlayerActivity.EXTRA_URL, movie.url)
                .putExtra(PlayerActivity.EXTRA_TITLE, movie.displayTitle)
                .putExtra(PlayerActivity.EXTRA_UA, movie.userAgent)
                .putExtra(PlayerActivity.EXTRA_REFERER, movie.referer)
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Kök ekran: yükleniyor / hata / film listesi                        */
/* ------------------------------------------------------------------ */

@Composable
private fun Root(vm: MainViewModel, onPlay: (Movie) -> Unit) {
    val state by vm.state.collectAsState()
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
    ) {
        when (val s = state) {
            is UiState.Loading -> LoadingScreen(s.message)
            is UiState.Error -> ErrorScreen(s.message, vm::load)
            is UiState.Ready -> Browser(s.movies, onPlay)
        }
    }
}

@Composable
private fun LoadingScreen(message: String) {
    val t = rememberInfiniteTransition(label = "loading")
    val pulse by t.animateFloat(
        initialValue = 0.94f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val glow by t.animateFloat(
        initialValue = 0.25f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    val dotsRaw by t.animateFloat(
        initialValue = 0f, targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "dots",
    )
    val n = dotsRaw.toInt().coerceIn(0, 3)
    val dots = ".".repeat(n) + "\u00A0".repeat(3 - n)

    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(300.dp)
                    .background(
                        Brush.radialGradient(listOf(Gold.copy(alpha = glow * 0.35f), Color.Transparent))
                    )
            )
            Image(
                painter = painterResource(R.drawable.sh_sinema_logo),
                contentDescription = "SH Sinema",
                modifier = Modifier
                    .size(160.dp)
                    .graphicsLayer { scaleX = pulse; scaleY = pulse }
                    .clip(RoundedCornerShape(36.dp)),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "SH SİNEMA",
            color = Gold,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            letterSpacing = 6.sp,
        )
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(
            modifier = Modifier.width(260.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = Gold,
            trackColor = Color.White.copy(alpha = 0.12f),
        )
        Spacer(Modifier.height(14.dp))
        Text(message + dots, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
        Spacer(Modifier.height(4.dp))
        Text("Lütfen bekleyin", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { withFrameNanos { }; fr.requestFocus() } }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.sh_sinema_logo),
            contentDescription = null,
            modifier = Modifier.size(96.dp).clip(RoundedCornerShape(22.dp)),
        )
        Spacer(Modifier.height(16.dp))
        Text("Filmler yüklenemedi", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        TvButton("Tekrar dene", Modifier.focusRequester(fr), onRetry)
    }
}

/* ------------------------------------------------------------------ */
/*  Ana ekran: solda kategoriler, sağda film ızgarası                  */
/* ------------------------------------------------------------------ */

private data class Category(val key: String, val label: String, val count: Int)

@Composable
private fun Browser(movies: List<Movie>, onPlay: (Movie) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var categoryKey by rememberSaveable { mutableStateOf(ALL_KEY) }
    val focused = remember { mutableStateOf<Movie?>(null) }
    val compact = LocalConfiguration.current.screenWidthDp < 600

    val unique = remember(movies) { movies.distinctBy { it.url } }
    val categories = remember(movies) {
        val counts = movies.groupingBy { it.group }.eachCount()
        listOf(Category(ALL_KEY, "Tümü", unique.size)) +
            movies.map { it.group }.distinct()
                .map { Category(it, categoryLabel(it), counts.getValue(it)) }
    }
    val current = categories.firstOrNull { it.key == categoryKey } ?: categories.first()
    val filtered = remember(movies, query, categoryKey) {
        val q = normalizeForSearch(query.trim())
        val base = if (categoryKey == ALL_KEY) unique else movies.filter { it.group == categoryKey }
        if (q.isEmpty()) base else base.filter { it.searchKey.contains(q) }
    }

    // Kumanda: Geri tuşu önce sol menüye döner, menüdeyken uygulamadan çıkar.
    val sidebarFocus = remember { FocusRequester() }
    var sidebarHasFocus by remember { mutableStateOf(true) }
    BackHandler(enabled = !sidebarHasFocus) { runCatching { sidebarFocus.requestFocus() } }
    LaunchedEffect(Unit) { runCatching { withFrameNanos { }; sidebarFocus.requestFocus() } }

    Row(Modifier.fillMaxSize()) {
        Sidebar(
            categories = categories,
            selectedKey = categoryKey,
            compact = compact,
            selectedFocus = sidebarFocus,
            onFocusChange = { sidebarHasFocus = it },
            onSelect = { categoryKey = it },
        )
        Column(Modifier.weight(1f).fillMaxHeight()) {
            TopBar(
                title = current.label,
                count = filtered.size,
                query = query,
                searching = searching,
                compact = compact,
                onQuery = { query = it },
                onSearching = { searching = it },
            )
            if (!compact) InfoBar(focused)
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("Sonuç bulunamadı", color = Color.White.copy(alpha = 0.6f), fontSize = 18.sp)
                }
            } else {
                MovieGrid(filtered, focused, onPlay, scrollKey = categoryKey + "|" + query)
            }
        }
    }
}

@Composable
private fun Sidebar(
    categories: List<Category>,
    selectedKey: String,
    compact: Boolean,
    selectedFocus: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    Column(
        Modifier
            .width(if (compact) 150.dp else 270.dp)
            .fillMaxHeight()
            .background(SidebarBg)
            .onFocusChanged { onFocusChange(it.hasFocus) }
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.sh_sinema_logo),
            contentDescription = "SH Sinema",
            modifier = Modifier.size(if (compact) 72.dp else 104.dp).clip(RoundedCornerShape(22.dp)),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "KATEGORİLER",
            color = Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(categories, key = { it.key }) { c ->
                val selected = c.key == selectedKey
                CategoryItem(
                    c = c,
                    selected = selected,
                    compact = compact,
                    modifier = if (selected) Modifier.focusRequester(selectedFocus) else Modifier,
                    onClick = { onSelect(c.key) },
                )
            }
        }
    }
}

@Composable
private fun CategoryItem(
    c: Category,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(
                when {
                    focused -> Gold
                    selected -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        !selected -> Color.Transparent
                        focused -> Color.Black
                        else -> Gold
                    }
                )
        )
        Spacer(Modifier.width(10.dp))
        Text(
            c.label,
            modifier = Modifier.weight(1f),
            color = if (focused) Color.Black else Color.White,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (compact) 13.sp else 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "${c.count}",
            color = if (focused) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun TopBar(
    title: String,
    count: Int,
    query: String,
    searching: Boolean,
    compact: Boolean,
    onQuery: (String) -> Unit,
    onSearching: (Boolean) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val fieldFocus = remember { FocusRequester() }
    val buttonFocus = remember { FocusRequester() }
    LaunchedEffect(searching) {
        if (searching) runCatching { withFrameNanos { }; fieldFocus.requestFocus() }
    }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = if (compact) 18.sp else 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$count film", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        if (searching || query.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.width(if (compact) 170.dp else 320.dp).focusRequester(fieldFocus),
                singleLine = true,
                placeholder = { Text("Film, oyuncu veya tür ara") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.moveFocus(FocusDirection.Down) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Gold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                    cursorColor = Gold,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                    unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                ),
            )
            Spacer(Modifier.width(8.dp))
            TvButton("✕") {
                onQuery("")
                onSearching(false)
                scope.launch { delay(120); runCatching { buttonFocus.requestFocus() } }
            }
        } else {
            TvButton("🔍  Ara", Modifier.focusRequester(buttonFocus)) { onSearching(true) }
        }
    }
}

@Composable
private fun InfoBar(focus: State<Movie?>) {
    val m = focus.value
    Column(
        Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (m == null) {
            Text(
                "Yön tuşlarıyla gezin   •   OK ile oynat   •   Geri ile kategorilere dön",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 14.sp,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    m.displayTitle,
                    modifier = Modifier.weight(1f, fill = false),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                m.year?.let {
                    Spacer(Modifier.width(10.dp))
                    Text(it, color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            m.info?.let {
                Text(
                    it,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MovieGrid(
    movies: List<Movie>,
    focus: MutableState<Movie?>,
    onPlay: (Movie) -> Unit,
    scrollKey: String,
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(scrollKey) { gridState.scrollToItem(0) }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        gridItems(movies, key = { it.id }) { movie ->
            MovieCard(movie, focus) { onPlay(movie) }
        }
    }
}

@Composable
private fun MovieCard(movie: Movie, focus: MutableState<Movie?>, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "cardScale")
    val shape = RoundedCornerShape(14.dp)
    val ctx = LocalContext.current
    val request = remember(movie.logo) {
        ImageRequest.Builder(ctx).data(movie.logo).crossfade(true).build()
    }

    Box(
        Modifier
            .aspectRatio(2f / 3f)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) focus.value = movie
            }
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Gold else Color.White.copy(alpha = 0.08f),
                shape = shape,
            )
            .clip(shape)
            .background(CardBg)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = request,
            contentDescription = movie.displayTitle,
            contentScale = ContentScale.Crop,
            placeholder = ColorPainter(CardBg),
            error = ColorPainter(CardBg),
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                .padding(start = 8.dp, end = 8.dp, top = 28.dp, bottom = 8.dp)
        ) {
            Text(
                movie.displayTitle,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        movie.year?.let {
            Text(
                it,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                color = Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/*  Kumandaya uygun buton                                              */
/* ------------------------------------------------------------------ */

@Composable
private fun TvButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(24.dp))
            .background(if (focused) Gold else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (focused) Color.Black else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}
