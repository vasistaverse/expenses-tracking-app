package app.expenseaudit.core

/** Starting categories and keyword rules. Every one can be edited or removed in the app. */
object DefaultData {
    /** Categories that move money around rather than spend it, so audits leave them out of spending. */
    val nonSpendCategories = setOf("Transfers", "Investments", "Card Payments", "Income")

    val categories = listOf(
        "Food & Dining", "Groceries", "Transport", "Fuel", "Shopping", "Bills & Utilities", "Rent",
        "Health", "Entertainment", "Travel", "Education", "EMI & Loans", "Insurance", "Fees & Charges",
        "Cash Withdrawal", "Investments", "Transfers", "Card Payments", "Income", "Other",
    )

    /** Keywords match the start of a word; a trailing space means the exact word. */
    val keywords: Map<String, List<String>> = mapOf(
        "Food & Dining" to listOf("swiggy", "zomato", "eatsure", "dominos", "mcdonald", "kfc", "starbucks", "restaurant", "cafe", "bakery", "pizza", "biryani"),
        "Groceries" to listOf("bigbasket", "blinkit", "zepto", "instamart", "dmart", "jiomart", "ratnadeep", "more retail", "grocer", "supermarket", "kirana"),
        "Transport" to listOf("uber", "ola ", "olacabs", "rapido", "namma yatri", "metro", "fastag", "parking"),
        "Fuel" to listOf("petrol", "fuel", "hpcl", "bpcl", "iocl", "indian oil", "filling station", "shell "),
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "tata cliq", "croma", "reliance digital", "decathlon"),
        "Bills & Utilities" to listOf("electricity", "tsspdcl", "bescom", "airtel", "jio", "vodafone", "bsnl", "act fibernet", "broadband", "recharge", "dth", "tata play", "water bill", "gas bill", "billdesk", "bill payment"),
        "Rent" to listOf("rent ", "nobroker", "house rent"),
        "Health" to listOf("pharmacy", "apollo", "medplus", "hospital", "clinic", "diagnostic", "1mg", "pharmeasy", "practo", "netmeds"),
        "Entertainment" to listOf("netflix", "spotify", "prime video", "hotstar", "bookmyshow", "pvr", "inox", "youtube premium", "sonyliv", "zee5"),
        "Travel" to listOf("irctc", "makemytrip", "goibibo", "indigo", "air india", "akasa", "cleartrip", "redbus", "oyo", "ixigo", "yatra"),
        "Education" to listOf("udemy", "coursera", "course", "tuition", "school fee", "college"),
        "EMI & Loans" to listOf("emi ", "loan", "bajaj finance", "home credit"),
        "Insurance" to listOf("insurance", "lic ", "premium", "policybazaar"),
        "Fees & Charges" to listOf("charges", "charge ", "fee ", "fees ", "annual fee", "late payment", "finance charge", "interest charged", "gst on", "penalty"),
        "Cash Withdrawal" to listOf("atm ", "atw", "nwd", "cash wdl", "cash withdrawal"),
        "Investments" to listOf("zerodha", "groww", "upstox", "mutual fund", "sip ", "nps ", "ppf ", "kuvera", "coin by zerodha"),
        "Card Payments" to listOf("credit card payment", "cc payment", "card payment", "payment received", "thank you for payment", "autopay"),
        "Income" to listOf("salary", "interest credit", "int pd", "refund", "cashback"),
    )
}
