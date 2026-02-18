package com.example.apidb

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// --- 1. MODERN RED THEME ---
val BrandRed = Color(0xFFE31837)      // สีแดงหลัก
val BrandRedLight = Color(0xFFFFEBEE) // สีแดงอ่อนสำหรับพื้นหลังเบาๆ
val SoftGray = Color(0xFFF8F9FA)      // สีพื้นหลังแอป
val PriceColor = Color(0xFFEE4D2D)    // สีส้มแดงสำหรับราคา

// --- 2. DATA MODELS (คงเดิม) ---
data class Product(val id: Int, val title: String, val price: Double, val description: String, val category: String, val image: String)
data class CartItem(val product: Product, var quantity: Int, var isSelected: Boolean = true)
data class Order(val id: String, val date: String, val items: List<CartItem>, val totalAmount: Double)

// --- 3. API & DATA MANAGER (คงเดิม) ---
interface ApiService { @GET("products") suspend fun getProducts(): List<Product> }
object RetrofitClient {
    private const val BASE_URL = "https://fakestoreapi.com/"
    val api: ApiService by lazy { Retrofit.Builder().baseUrl(BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java) }
}

class DataManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("shopx_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    fun getCart(): MutableList<CartItem> {
        val json = prefs.getString("cart", null) ?: return mutableListOf()
        return gson.fromJson(json, object : TypeToken<MutableList<CartItem>>() {}.type)
    }
    fun saveCart(cart: List<CartItem>) = prefs.edit().putString("cart", gson.toJson(cart)).apply()
    fun getHistory(): MutableList<Order> {
        val json = prefs.getString("history", null) ?: return mutableListOf()
        return gson.fromJson(json, object : TypeToken<MutableList<Order>>() {}.type)
    }
    fun addOrder(order: Order) {
        val history = getHistory().apply { add(0, order) }
        prefs.edit().putString("history", gson.toJson(history)).apply()
    }
}

// --- 4. MAIN ACTIVITY ---
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ShopXApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopXApp() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val dataManager = remember { DataManager(context) }
    var cartItemCount by remember { mutableIntStateOf(dataManager.getCart().sumOf { it.quantity }) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text("SHOPXSTORE", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, color = Color.White)
                },
                actions = {
                    IconButton(onClick = { navController.navigate("cart") }) {
                        BadgedBox(badge = { if(cartItemCount > 0) Badge { Text(cartItemCount.toString()) } }) {
                            Icon(Icons.Default.ShoppingCart, "Cart", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = BrandRed)
            )
        },
        bottomBar = {
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            if (currentRoute == "home" || currentRoute == "history") {
                NavigationBar(
                    containerColor = Color.White,
                    tonalElevation = 8.dp) {
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Storefront, null) },
                        label = { Text("หน้าแรก") },
                        selected = currentRoute == "home",
                        onClick = { navController.navigate("home") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = BrandRed, indicatorColor = BrandRedLight)
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.ReceiptLong, null) },
                        label = { Text("รายการสั่งซื้อ") },
                        selected = currentRoute == "history",
                        onClick = { navController.navigate("history") },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = BrandRed, indicatorColor = BrandRedLight)
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(navController, startDestination = "home", Modifier.padding(innerPadding)) {
            composable("home") { HomeScreen(navController) }
            composable("detail/{productId}") { backStackEntry ->
                val id = backStackEntry.arguments?.getString("productId")?.toIntOrNull()
                if (id != null) ProductDetailScreen(id, navController, dataManager) { cartItemCount = dataManager.getCart().sumOf { it.quantity } }
            }
            composable("cart") { CartScreen(navController, dataManager) { cartItemCount = dataManager.getCart().sumOf { it.quantity } } }
            composable("history") { HistoryScreen(dataManager) }
        }
    }
}

// --- 5. ENHANCED UI COMPONENTS ---

@Composable
fun HomeScreen(navController: NavHostController) {
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        try {
            products = withContext(Dispatchers.IO) { RetrofitClient.api.getProducts() }
        } catch (e: Exception) { } finally { isLoading = false }
    }

    if (isLoading) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = BrandRed) }
    } else {
        Column(Modifier.background(SoftGray)) {
            // Promo Banner Placeholder
            Box(modifier = Modifier.fillMaxWidth().height(60.dp).background(BrandRedLight), contentAlignment = Alignment.Center) {
                Text("🔥 โปรโมชั่นเปิดร้านใหม่ ลดสูงสุด 50%!", color = BrandRed, fontWeight = FontWeight.Bold)
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(products) { product ->
                    ProductCard(product) { navController.navigate("detail/${product.id}") }
                }
            }
        }
    }
}

@Composable
fun ProductCard(product: Product, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.shadow(4.dp, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            AsyncImage(
                model = product.image,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(160.dp).background(Color.White).padding(12.dp),
                contentScale = ContentScale.Fit
            )
            Column(Modifier.padding(12.dp)) {
                Text(product.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, minLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("฿", fontSize = 12.sp, color = PriceColor, fontWeight = FontWeight.Bold)
                    Text("${product.price}", fontSize = 18.sp, color = PriceColor, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun ProductDetailScreen(productId: Int, navController: NavHostController, dataManager: DataManager, onUpdate: () -> Unit) {
    var product by remember { mutableStateOf<Product?>(null) }
    var qty by remember { mutableIntStateOf(1) }
    val context = LocalContext.current

    LaunchedEffect(productId) {
        product = withContext(Dispatchers.IO) { RetrofitClient.api.getProducts().find { it.id == productId } }
    }

    product?.let { p ->
        Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState())) {
            Box {
                AsyncImage(model = p.image, contentDescription = null, modifier = Modifier.fillMaxWidth().height(350.dp).padding(24.dp), contentScale = ContentScale.Fit)
                IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.padding(16.dp).background(Color.Black.copy(0.1f), CircleShape)) {
                    Icon(Icons.Default.ArrowBack, null, tint = Color.White)
                }
            }

            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), shadowElevation = 16.dp) {
                Column(Modifier.padding(24.dp)) {
                    Text(p.category.uppercase(), color = BrandRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(p.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    Text("฿${p.price}", fontSize = 28.sp, color = PriceColor, fontWeight = FontWeight.ExtraBold)

                    Spacer(Modifier.height(16.dp))
                    Text("รายละเอียดสินค้า", fontWeight = FontWeight.Bold)
                    Text(p.description, color = Color.Gray, fontSize = 15.sp, lineHeight = 22.sp)

                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().background(SoftGray, RoundedCornerShape(12.dp)).padding(8.dp)) {
                        Text("จำนวน", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { if(qty > 1) qty-- }) { Icon(Icons.Default.RemoveCircleOutline, null, tint = BrandRed) }
                        Text("$qty", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { qty++ }) { Icon(Icons.Default.AddCircleOutline, null, tint = BrandRed) }
                    }

                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            val cart = dataManager.getCart()
                            cart.find { it.product.id == p.id }?.let { it.quantity += qty } ?: cart.add(CartItem(p, qty))
                            dataManager.saveCart(cart)
                            onUpdate()
                            Toast.makeText(context, "เพิ่มลงตะกร้าแล้ว", Toast.LENGTH_SHORT).show()
                            navController.popBackStack()
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.AddShoppingCart, null)
                        Spacer(Modifier.width(8.dp))
                        Text("ใส่ตะกร้าเลย", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CartScreen(navController: NavHostController, dataManager: DataManager, onUpdate: () -> Unit) {
    var items by remember { mutableStateOf(dataManager.getCart()) }
    val total = items.filter { it.isSelected }.sumOf { it.product.price * it.quantity }

    Column(Modifier.fillMaxSize().background(SoftGray)) {
        LazyColumn(Modifier.weight(1f).padding(12.dp)) {
            items(items) { item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(item.isSelected, { item.isSelected = it; dataManager.saveCart(items); items = ArrayList(items); onUpdate() }, colors = CheckboxDefaults.colors(checkedColor = BrandRed))
                        AsyncImage(model = item.product.image, contentDescription = null, Modifier.size(70.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(4.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(item.product.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                            Text("฿${item.product.price}", color = PriceColor, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { if(item.quantity > 1) { item.quantity--; dataManager.saveCart(items); items = ArrayList(items); onUpdate() } }, Modifier.size(30.dp)) { Icon(Icons.Default.Remove, null, Modifier.size(16.dp)) }
                                Text("${item.quantity}", Modifier.padding(horizontal = 8.dp))
                                IconButton(onClick = { item.quantity++; dataManager.saveCart(items); items = ArrayList(items); onUpdate() }, Modifier.size(30.dp)) { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) }
                            }
                        }
                        IconButton(onClick = { items.remove(item); dataManager.saveCart(items); items = ArrayList(items); onUpdate() }) { Icon(Icons.Default.Delete, null, tint = Color.LightGray) }
                    }
                }
            }
        }

        Surface(Modifier.fillMaxWidth(), shadowElevation = 20.dp, color = Color.White) {
            Row(Modifier.padding(20.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ยอดรวมสุทธิ", fontSize = 14.sp, color = Color.Gray)
                    Text("฿${String.format("%.2f", total)}", fontSize = 22.sp, color = PriceColor, fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = {
                        val selected = items.filter { it.isSelected }
                        if(selected.isNotEmpty()) {
                            dataManager.addOrder(Order(UUID.randomUUID().toString().take(8).uppercase(), SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date()), selected, total))
                            val remain = items.filter { !it.isSelected }
                            dataManager.saveCart(remain)
                            onUpdate()
                            navController.navigate("history")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp).width(140.dp),
                    enabled = items.any { it.isSelected }
                ) { Text("ชำระเงิน", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun HistoryScreen(dataManager: DataManager) {
    val history = remember { dataManager.getHistory() }
    Column(Modifier.fillMaxSize().background(SoftGray).padding(16.dp)) {
        Text("ประวัติการสั่งซื้อ", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = BrandRed)
        Spacer(Modifier.height(16.dp))
        if(history.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { Text("ไม่มีรายการสั่งซื้อ", color = Color.Gray) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(history) { order ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("คำสั่งซื้อ #${order.id}", fontWeight = FontWeight.Bold, color = Color.Gray)
                                Text(order.date, fontSize = 12.sp, color = Color.LightGray)
                            }
                            Divider(Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)
                            order.items.forEach {
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
                                    Text(it.product.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                    Text("x${it.quantity}", Modifier.padding(horizontal = 8.dp), fontSize = 14.sp)
                                    Text("฿${it.product.price * it.quantity}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                            Divider(Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("ยอดรวมทั้งหมด", fontWeight = FontWeight.Bold)
                                Text("฿${String.format("%.2f", order.totalAmount)}", color = BrandRed, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}