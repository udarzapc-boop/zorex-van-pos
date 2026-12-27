package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object ZorexApiClient {
    const val DEFAULT_API_URL = ZorexLocalStorage.DEFAULT_API_URL

    @Volatile
    var apiUrlProvider: () -> String = { DEFAULT_API_URL }

    fun getApiUrl(): String {
        val url = apiUrlProvider().trim()
        return if (url.isEmpty()) DEFAULT_API_URL else url
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val plainTextMediaType = "text/plain; charset=utf-8".toMediaType()

    suspend fun ping(testUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = testUrl.trim()
            if (!base.startsWith("http://") && !base.startsWith("https://")) {
                throw IllegalArgumentException("URL must start with https:// or http://")
            }
            val sep = if (base.contains("?")) "&" else "?"
            val url = "$base${sep}action=ping&t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${response.message}")
                }
                if (body.trim().startsWith("<")) {
                    throw IllegalStateException("Received HTML page instead of JSON. Check Apps Script deployment access (Anyone).")
                }
                val parsed = runCatching { JSONObject(body.trim()) }.getOrNull()
                val status = parsed?.let { SafeHelpers.safeStr(it.opt("status")) } ?: ""
                val msg = parsed?.let { SafeHelpers.safeStr(it.opt("message")) } ?: ""
                when {
                    status.equals("error", ignoreCase = true) ->
                        throw IllegalStateException(msg.ifEmpty { "Server returned error" })
                    msg.isNotEmpty() -> "Connected: $msg"
                    else -> "Connection successful (HTTP ${response.code})"
                }
            }
        }
    }

    suspend fun getBootstrapData(sheetId: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val base = getApiUrl()
            val sep = if (base.contains("?")) "&" else "?"
            val encodedSheetId = URLEncoder.encode(sheetId.trim(), "UTF-8")
            val url = "$base${sep}action=getBootstrapData&sheetId=$encodedSheetId&t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server error HTTP ${response.code}")
                }
                val json = parseFlexibleJson(body)
                if (json.has("error") && SafeHelpers.safeStr(json.opt("error")).isNotEmpty()) {
                    throw IllegalStateException(SafeHelpers.safeStr(json.opt("error")))
                }
                unwrapDataObject(json)
            }
        }
    }

    sealed class PostOutcome {
        data class Success(val json: JSONObject) : PostOutcome()
        data class NetworkError(val reason: String) : PostOutcome()
        data class ServerRejected(val reason: String) : PostOutcome()
    }

    suspend fun postPayloadDetailed(payload: JSONObject, sheetId: String): PostOutcome = withContext(Dispatchers.IO) {
        try {
            val bodyJson = JSONObject(payload.toString())
            if (sheetId.isNotBlank()) {
                bodyJson.put("sheetId", sheetId.trim())
            }
            val requestBody = bodyJson.toString().toRequestBody(plainTextMediaType)
            val request = Request.Builder()
                .url(getApiUrl())
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return@withContext PostOutcome.ServerRejected("HTTP ${response.code}: ${response.message.ifBlank { "Server error" }}")
                }
                val trimmed = body.trim()
                if (trimmed.isEmpty()) {
                    return@withContext PostOutcome.ServerRejected("Empty response from server")
                }
                if (trimmed.startsWith("<")) {
                    return@withContext PostOutcome.ServerRejected("Invalid HTML response from Apps Script. Check deployment permissions.")
                }
                val json = try {
                    JSONObject(trimmed)
                } catch (e: Exception) {
                    return@withContext PostOutcome.ServerRejected("Invalid JSON response from server: ${trimmed.take(80)}")
                }
                val hasSuccessField = json.has("success")
                val successVal = json.optBoolean("success", true)
                val statusStr = SafeHelpers.safeStr(json.opt("status")).lowercase()
                val errStr = SafeHelpers.safeStr(json.opt("error"))
                val msgStr = SafeHelpers.safeStr(json.opt("message"))

                if ((hasSuccessField && !successVal) || statusStr == "error" || errStr.isNotEmpty()) {
                    val reason = msgStr.ifBlank { errStr.ifBlank { "Server rejected transaction (success=false)" } }
                    return@withContext PostOutcome.ServerRejected(reason)
                }
                PostOutcome.Success(json)
            }
        } catch (e: java.io.IOException) {
            PostOutcome.NetworkError(e.message ?: "No network connection")
        } catch (e: Exception) {
            PostOutcome.NetworkError(e.message ?: "Connection failed")
        }
    }

    suspend fun postPayload(payload: JSONObject, sheetId: String): Result<JSONObject> {
        return when (val outcome = postPayloadDetailed(payload, sheetId)) {
            is PostOutcome.Success -> Result.success(outcome.json)
            is PostOutcome.NetworkError -> Result.failure(java.io.IOException(outcome.reason))
            is PostOutcome.ServerRejected -> Result.failure(IllegalStateException(outcome.reason))
        }
    }

    private fun parseFlexibleJson(raw: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.startsWith("<")) {
            throw IllegalStateException("Unexpected HTML response from Apps Script. Verify deployment permissions.")
        }
        return JSONObject(trimmed)
    }

    private fun unwrapDataObject(root: JSONObject): JSONObject {
        val dataObj = root.optJSONObject("data")
        if (dataObj != null && (dataObj.has("Users_Roles") || dataObj.has("Customers") || dataObj.has("Products"))) {
            return dataObj
        }
        return root
    }
}

object BootstrapParser {
    fun parseUsers(root: JSONObject): List<RepUser> {
        val arr = optArray(root, "Users_Roles", "users_roles", "Users", "users")
        val list = mutableListOf<RepUser>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val username = SafeHelpers.safeStr(obj.opt("Username"), SafeHelpers.safeStr(obj.opt("username")))
            if (username.isEmpty()) continue
            list.add(
                RepUser(
                    userId = SafeHelpers.safeStr(obj.opt("User_ID"), SafeHelpers.safeStr(obj.opt("Rep_ID"), username)),
                    username = username,
                    password = SafeHelpers.safeStr(obj.opt("Password"), SafeHelpers.safeStr(obj.opt("password"))),
                    fullName = SafeHelpers.safeStr(obj.opt("Full_Name"), SafeHelpers.safeStr(obj.opt("Name"), username)),
                    roleName = SafeHelpers.safeStr(obj.opt("Role_Name"), SafeHelpers.safeStr(obj.opt("Role"), "Sales Rep")),
                    status = SafeHelpers.safeStr(obj.opt("Status"), "Active"),
                    phone = SafeHelpers.safeStr(obj.opt("Phone")),
                    vehicleNo = SafeHelpers.safeStr(obj.opt("Vehicle_No"), SafeHelpers.safeStr(obj.opt("Van_No")))
                )
            )
        }
        return list
    }

    fun parseProducts(root: JSONObject): List<Product> {
        val arr = optArray(root, "Products", "products", "Items", "Catalog")
        val list = mutableListOf<Product>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = SafeHelpers.safeStr(obj.opt("Product_ID"), SafeHelpers.safeStr(obj.opt("SKU"), "PRD-$i"))
            val name = SafeHelpers.safeStr(obj.opt("Product_Name"), SafeHelpers.safeStr(obj.opt("Name"), "Item $id"))
            val retail = SafeHelpers.safeNum(obj.opt("Retail_Price")).let {
                if (it > 0) it else SafeHelpers.safeNum(obj.opt("Unit_Price"))
            }
            val wholesale = SafeHelpers.safeNum(obj.opt("Wholesale_Price")).let {
                if (it > 0) it else retail
            }
            list.add(
                Product(
                    productId = id,
                    productName = name,
                    sku = SafeHelpers.safeStr(obj.opt("SKU"), id),
                    category = SafeHelpers.safeStr(obj.opt("Category"), "General"),
                    unit = SafeHelpers.safeStr(obj.opt("Unit"), "Pcs"),
                    wholesalePrice = wholesale,
                    retailPrice = if (retail > 0) retail else wholesale
                )
            )
        }
        return list
    }

    fun parseRoutes(root: JSONObject): List<RouteInfo> {
        val arr = optArray(root, "Routes", "routes")
        val list = mutableListOf<RouteInfo>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val routeId = SafeHelpers.safeStr(obj.opt("Route_ID"), SafeHelpers.safeStr(obj.opt("id")))
            if (routeId.isEmpty()) continue
            list.add(
                RouteInfo(
                    routeId = routeId,
                    routeName = SafeHelpers.safeStr(obj.opt("Route_Name"), routeId),
                    repId = SafeHelpers.safeStr(obj.opt("Linked_Rep_ID"), SafeHelpers.safeStr(obj.opt("Rep_ID"))),
                    area = SafeHelpers.safeStr(obj.opt("Area"))
                )
            )
        }
        return list
    }

    fun parseCustomers(root: JSONObject): List<Customer> {
        val arr = optArray(root, "Customers", "customers", "Shops")
        val list = mutableListOf<Customer>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = SafeHelpers.safeStr(obj.opt("Customer_ID"), SafeHelpers.safeStr(obj.opt("Shop_ID"), "CUST-$i"))
            val shopName = SafeHelpers.safeStr(obj.opt("Shop_Name"), SafeHelpers.safeStr(obj.opt("Customer_Name"), "Shop $id"))
            list.add(
                Customer(
                    customerId = id,
                    shopName = shopName,
                    ownerName = SafeHelpers.safeStr(obj.opt("Owner_Name"), SafeHelpers.safeStr(obj.opt("Contact_Name"))),
                    phone = SafeHelpers.safeStr(obj.opt("Phone"), SafeHelpers.safeStr(obj.opt("Mobile"))),
                    address = SafeHelpers.safeStr(obj.opt("Address"), SafeHelpers.safeStr(obj.opt("City"))),
                    routeId = SafeHelpers.safeStr(obj.opt("Route_ID"), SafeHelpers.safeStr(obj.opt("Route"))),
                    creditLimit = SafeHelpers.safeNum(obj.opt("Credit_Limit")),
                    creditBalance = SafeHelpers.safeNum(obj.opt("Credit_Balance")),
                    status = SafeHelpers.safeStr(obj.opt("Status"), "Active")
                )
            )
        }
        return list
    }

    fun parseVanLoadings(root: JSONObject, products: List<Product>): List<VanLoading> {
        val arr = optArray(root, "Van_Loadings", "van_loadings", "Loadings")
        val itemsArr = optArray(root, "Van_Loading_Items", "Loading_Items")
        val productMap = products.associateBy { it.productId }

        val groupedFlatItems = mutableMapOf<String, MutableList<LoadedItem>>()
        for (i in 0 until itemsArr.length()) {
            val row = itemsArr.optJSONObject(i) ?: continue
            val lId = SafeHelpers.safeStr(row.opt("Loading_ID"))
            val pId = SafeHelpers.safeStr(row.opt("Product_ID"))
            if (lId.isNotEmpty() && pId.isNotEmpty()) {
                val prod = productMap[pId]
                groupedFlatItems.getOrPut(lId) { mutableListOf() }.add(
                    LoadedItem(
                        productId = pId,
                        productName = SafeHelpers.safeStr(row.opt("Product_Name"), prod?.productName ?: pId),
                        sku = SafeHelpers.safeStr(row.opt("SKU"), prod?.sku ?: pId),
                        loadedQty = SafeHelpers.safeInt(row.opt("Loaded_Qty")).let { if (it > 0) it else SafeHelpers.safeInt(row.opt("Qty")) },
                        unitPrice = SafeHelpers.safeNum(row.opt("Unit_Price")).let { if (it > 0) it else (prod?.wholesalePrice ?: 0.0) }
                    )
                )
            }
        }

        // Also handle case where Van_Loadings itself has one row per product with duplicate Loading_ID
        val byLoadingId = linkedMapOf<String, VanLoading>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val loadingId = SafeHelpers.safeStr(obj.opt("Loading_ID"), "LD-$i")
            val repId = SafeHelpers.safeStr(obj.opt("Linked_Rep_ID"), SafeHelpers.safeStr(obj.opt("Rep_ID")))
            val vehicleNo = SafeHelpers.safeStr(obj.opt("Vehicle_No"), SafeHelpers.safeStr(obj.opt("Van_No"), "VAN-01"))
            val date = SafeHelpers.safeStr(obj.opt("Date"), SafeHelpers.safeStr(obj.opt("Loading_Date")))
            val status = SafeHelpers.safeStr(obj.opt("Status"), "Active")

            val parsedItems = mutableListOf<LoadedItem>()
            // 1. Check nested JSON string or JSONArray in Items / Items_JSON / Products_JSON / Stock_JSON
            val rawItems = obj.opt("Items") ?: obj.opt("Items_JSON") ?: obj.opt("Products_JSON") ?: obj.opt("Stock_JSON")
            val jsonItemsArray: JSONArray? = when (rawItems) {
                is JSONArray -> rawItems
                is String -> runCatching {
                    val t = rawItems.trim()
                    if (t.startsWith("[")) JSONArray(t) else null
                }.getOrNull()
                else -> null
            }
            if (jsonItemsArray != null) {
                for (j in 0 until jsonItemsArray.length()) {
                    val itemObj = jsonItemsArray.optJSONObject(j) ?: continue
                    val pId = SafeHelpers.safeStr(itemObj.opt("Product_ID"), SafeHelpers.safeStr(itemObj.opt("productId")))
                    if (pId.isEmpty()) continue
                    val prod = productMap[pId]
                    val qty = SafeHelpers.safeInt(itemObj.opt("Loaded_Qty")).let {
                        if (it > 0) it else SafeHelpers.safeInt(itemObj.opt("Qty")).let { q2 ->
                            if (q2 > 0) q2 else SafeHelpers.safeInt(itemObj.opt("qty"))
                        }
                    }
                    parsedItems.add(
                        LoadedItem(
                            productId = pId,
                            productName = SafeHelpers.safeStr(itemObj.opt("Product_Name"), SafeHelpers.safeStr(itemObj.opt("productName"), prod?.productName ?: pId)),
                            sku = SafeHelpers.safeStr(itemObj.opt("SKU"), prod?.sku ?: pId),
                            loadedQty = qty,
                            unitPrice = SafeHelpers.safeNum(itemObj.opt("Unit_Price")).let { if (it > 0) it else (prod?.wholesalePrice ?: 0.0) }
                        )
                    )
                }
            }

            // 2. Check if row itself is a single product loading row
            val rowProdId = SafeHelpers.safeStr(obj.opt("Product_ID"))
            if (rowProdId.isNotEmpty() && parsedItems.isEmpty()) {
                val prod = productMap[rowProdId]
                val qty = SafeHelpers.safeInt(obj.opt("Loaded_Qty")).let {
                    if (it > 0) it else SafeHelpers.safeInt(obj.opt("Qty"))
                }
                parsedItems.add(
                    LoadedItem(
                        productId = rowProdId,
                        productName = SafeHelpers.safeStr(obj.opt("Product_Name"), prod?.productName ?: rowProdId),
                        sku = SafeHelpers.safeStr(obj.opt("SKU"), prod?.sku ?: rowProdId),
                        loadedQty = qty,
                        unitPrice = SafeHelpers.safeNum(obj.opt("Unit_Price")).let { if (it > 0) it else (prod?.wholesalePrice ?: 0.0) }
                    )
                )
            }

            // 3. Check separate Loading_Items sheet
            groupedFlatItems[loadingId]?.let { extra ->
                if (parsedItems.isEmpty()) parsedItems.addAll(extra)
            }

            val existing = byLoadingId[loadingId]
            if (existing == null) {
                byLoadingId[loadingId] = VanLoading(
                    loadingId = loadingId,
                    repId = repId,
                    vehicleNo = vehicleNo,
                    date = date,
                    status = status,
                    items = parsedItems
                )
            } else {
                byLoadingId[loadingId] = existing.copy(
                    items = existing.items + parsedItems
                )
            }
        }
        return byLoadingId.values.toList()
    }

    fun parseInvoices(root: JSONObject): List<InvoiceRecord> {
        val arr = optArray(root, "Invoices", "invoices", "Sales")
        val list = mutableListOf<InvoiceRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val invId = SafeHelpers.safeStr(obj.opt("Invoice_ID"), SafeHelpers.safeStr(obj.opt("invoiceId")))
            if (invId.isEmpty()) continue
            val ts = SafeHelpers.safeStr(obj.opt("Timestamp"), SafeHelpers.safeStr(obj.opt("Date")))
            val date = SafeHelpers.datePart(SafeHelpers.safeStr(obj.opt("Date"), ts))
            val items = parseInvoiceLines(obj.opt("Items") ?: obj.opt("Items_JSON"))
            val netTotal = SafeHelpers.safeNum(obj.opt("Net_Total")).let {
                if (it > 0 || SafeHelpers.safeStr(obj.opt("Payment_Type")).equals("Sample", ignoreCase = true)) it
                else SafeHelpers.safeNum(obj.opt("Total"))
            }
            val paid = SafeHelpers.safeNum(obj.opt("Paid_Amount"))
            val bal = SafeHelpers.safeNum(obj.opt("Balance_Due")).let {
                if (it > 0) it else maxOf(0.0, netTotal - paid)
            }
            list.add(
                InvoiceRecord(
                    invoiceId = invId,
                    date = date,
                    timestamp = ts.ifEmpty { date },
                    customerId = SafeHelpers.safeStr(obj.opt("Customer_ID")),
                    shopName = SafeHelpers.safeStr(obj.opt("Shop_Name"), SafeHelpers.safeStr(obj.opt("Customer_Name"))),
                    repId = SafeHelpers.safeStr(obj.opt("Rep_ID"), SafeHelpers.safeStr(obj.opt("Linked_Rep_ID"))),
                    loadingId = SafeHelpers.safeStr(obj.opt("Loading_ID")),
                    vehicleNo = SafeHelpers.safeStr(obj.opt("Vehicle_No")),
                    paymentType = SafeHelpers.safeStr(obj.opt("Payment_Type"), "Cash"),
                    grossTotal = SafeHelpers.safeNum(obj.opt("Gross_Total")).let { if (it > 0) it else netTotal },
                    discount = SafeHelpers.safeNum(obj.opt("Discount")),
                    netTotal = netTotal,
                    paidAmount = paid,
                    balanceDue = bal,
                    items = items,
                    isSynced = true
                )
            )
        }
        return list
    }

    fun parseCollections(root: JSONObject): List<CollectionRecord> {
        val arr = optArray(root, "Collections", "collections", "Payments")
        val list = mutableListOf<CollectionRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val colId = SafeHelpers.safeStr(obj.opt("Collection_ID"), SafeHelpers.safeStr(obj.opt("Payment_ID")))
            if (colId.isEmpty()) continue
            val ts = SafeHelpers.safeStr(obj.opt("Timestamp"), SafeHelpers.safeStr(obj.opt("Date")))
            val date = SafeHelpers.datePart(SafeHelpers.safeStr(obj.opt("Date"), ts))
            list.add(
                CollectionRecord(
                    collectionId = colId,
                    date = date,
                    timestamp = ts.ifEmpty { date },
                    customerId = SafeHelpers.safeStr(obj.opt("Customer_ID")),
                    shopName = SafeHelpers.safeStr(obj.opt("Shop_Name"), SafeHelpers.safeStr(obj.opt("Customer_Name"))),
                    repId = SafeHelpers.safeStr(obj.opt("Rep_ID"), SafeHelpers.safeStr(obj.opt("Linked_Rep_ID"))),
                    amount = SafeHelpers.safeNum(obj.opt("Amount")),
                    paymentMethod = SafeHelpers.safeStr(obj.opt("Payment_Method"), "Cash"),
                    referenceNo = SafeHelpers.safeStr(obj.opt("Reference_No")),
                    previousBalance = SafeHelpers.safeNum(obj.opt("Previous_Balance")),
                    newBalance = SafeHelpers.safeNum(obj.opt("New_Balance")),
                    isSynced = true
                )
            )
        }
        return list
    }

    fun parseInvoiceTemplate(root: JSONObject): InvoiceTemplateConfig {
        val directObj = root.optJSONObject("INVOICE_TEMPLATE")
        if (directObj != null) {
            return templateFromJson(directObj)
        }
        val arr = optArray(root, "System_Config", "system_config", "Config")
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = SafeHelpers.safeStr(obj.opt("Config_Key"), SafeHelpers.safeStr(obj.opt("Key")))
            if (key.equals("INVOICE_TEMPLATE", ignoreCase = true)) {
                val rawVal = obj.opt("Config_Value") ?: obj.opt("Value")
                when (rawVal) {
                    is JSONObject -> return templateFromJson(rawVal)
                    is String -> runCatching {
                        return templateFromJson(JSONObject(rawVal.trim()))
                    }
                }
            }
        }
        return InvoiceTemplateConfig()
    }

    private fun templateFromJson(obj: JSONObject): InvoiceTemplateConfig {
        return InvoiceTemplateConfig(
            companyName = SafeHelpers.safeStr(obj.opt("companyName"), "ZOREX DISTRIBUTION"),
            tagline = SafeHelpers.safeStr(obj.opt("tagline"), "Field Sales & Van Distribution"),
            address = SafeHelpers.safeStr(obj.opt("address"), "Colombo, Sri Lanka"),
            phone = SafeHelpers.safeStr(obj.opt("phone"), "+94 11 234 5678"),
            showCustomerBalance = obj.optBoolean("showCustomerBalance", true),
            footerNote = SafeHelpers.safeStr(obj.opt("footerNote"), "Thank you for your business!")
        )
    }

    private fun parseInvoiceLines(raw: Any?): List<InvoiceLine> {
        val arr: JSONArray = when (raw) {
            is JSONArray -> raw
            is String -> runCatching {
                val t = raw.trim()
                if (t.startsWith("[")) JSONArray(t) else JSONArray()
            }.getOrDefault(JSONArray())
            else -> JSONArray()
        }
        val list = mutableListOf<InvoiceLine>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pId = SafeHelpers.safeStr(obj.opt("Product_ID"), SafeHelpers.safeStr(obj.opt("productId")))
            val pName = SafeHelpers.safeStr(obj.opt("Product_Name"), SafeHelpers.safeStr(obj.opt("productName"), pId))
            val qty = SafeHelpers.safeInt(obj.opt("Qty")).let { if (it > 0) it else SafeHelpers.safeInt(obj.opt("qty")) }
            val freeQty = SafeHelpers.safeInt(obj.opt("Free_Qty")).let { if (it > 0) it else SafeHelpers.safeInt(obj.opt("freeQty")) }
            val price = SafeHelpers.safeNum(obj.opt("Unit_Price")).let { if (it > 0) it else SafeHelpers.safeNum(obj.opt("unitPrice")) }
            val total = SafeHelpers.safeNum(obj.opt("Line_Total")).let { if (it > 0) it else qty * price }
            list.add(
                InvoiceLine(
                    productId = pId,
                    productName = pName,
                    qty = qty,
                    freeQty = freeQty,
                    unitPrice = price,
                    lineTotal = total
                )
            )
        }
        return list
    }

    private fun optArray(root: JSONObject, vararg keys: String): JSONArray {
        for (key in keys) {
            val arr = root.optJSONArray(key)
            if (arr != null) return arr
        }
        return JSONArray()
    }
}
