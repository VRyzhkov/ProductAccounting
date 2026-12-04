package ru.productaccounting.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Product::class,
        PaymentMethod::class,
        ReceiptDocument::class,
        ReceiptItem::class,
        MenuPosition::class,
        MenuIngredient::class,
        ExpenseDocument::class,
        ExpenseItem::class,
        ExpenseAllocation::class,
        StockAdjustment::class,
        StockAdjustmentAllocation::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "product-accounting.db",
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE receipt_items ADD COLUMN totalCostMinor INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "UPDATE receipt_items SET totalCostMinor = " +
                        "CAST(ROUND(unitPriceMinor * CAST(quantity AS REAL)) AS INTEGER)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE expense_items ADD COLUMN comment TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tables = listOf(
                    "products",
                    "payment_methods",
                    "receipt_documents",
                    "receipt_items",
                    "menu_positions",
                    "menu_ingredients",
                    "expense_documents",
                    "expense_items",
                    "expense_allocations",
                )
                tables.forEach { table ->
                    db.execSQL("ALTER TABLE $table ADD COLUMN guid TEXT NOT NULL DEFAULT ''")
                    db.execSQL(
                        """
                        UPDATE $table SET guid =
                            lower(hex(randomblob(4))) || '-' ||
                            lower(hex(randomblob(2))) || '-4' ||
                            substr(lower(hex(randomblob(2))), 2) || '-' ||
                            substr('89ab', abs(random()) % 4 + 1, 1) ||
                            substr(lower(hex(randomblob(2))), 2) || '-' ||
                            lower(hex(randomblob(6)))
                        """.trimIndent()
                    )
                    db.execSQL("CREATE UNIQUE INDEX index_${table}_guid ON $table(guid)")
                }
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE menu_positions ADD COLUMN price INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE menu_ingredients ADD COLUMN choiceGroup TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE menu_ingredients SET choiceGroup = guid")
                db.execSQL("ALTER TABLE expense_items ADD COLUMN ingredientChoices TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payment_methods ADD COLUMN reportValueType TEXT NOT NULL DEFAULT 'SALE'")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_adjustments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        documentId INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        quantity TEXT NOT NULL,
                        paymentMethodId INTEGER NOT NULL,
                        guid TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(documentId) REFERENCES expense_documents(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                        FOREIGN KEY(paymentMethodId) REFERENCES payment_methods(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adjustments_documentId ON stock_adjustments(documentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adjustments_productId ON stock_adjustments(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adjustments_paymentMethodId ON stock_adjustments(paymentMethodId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_stock_adjustments_guid ON stock_adjustments(guid)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_adjustment_allocations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        stockAdjustmentId INTEGER NOT NULL,
                        receiptItemId INTEGER NOT NULL,
                        quantity TEXT NOT NULL,
                        guid TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(stockAdjustmentId) REFERENCES stock_adjustments(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(receiptItemId) REFERENCES receipt_items(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adjustment_allocations_stockAdjustmentId ON stock_adjustment_allocations(stockAdjustmentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_adjustment_allocations_receiptItemId ON stock_adjustment_allocations(receiptItemId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_stock_adjustment_allocations_guid ON stock_adjustment_allocations(guid)")
            }
        }
    }
}
