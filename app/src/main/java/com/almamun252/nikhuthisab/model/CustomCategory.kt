package com.almamun252.nikhuthisab.model

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

/** ইউজারের নিজের বানানো আয় বা ব্যয়ের ক্যাটাগরি। লেনদেন ও বাজেটে শুধু নামটা থাকে। */
@Keep
@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String = "",
    val isIncome: Boolean = false,
    // ডিলিট করা। সারিটা রাখা হয়, যাতে পুরোনো লেনদেনে থাকা নামটা বাছার তালিকায় ফিরে না আসে
    val isHidden: Boolean = false
)

/** বাছার তালিকা: আগে থেকে থাকা, নিজের বানানো, পুরোনো লেনদেনে ব্যবহার হওয়া, শেষে "অন্যান্য"। */
fun categoryOptions(
    defaults: List<String>,
    custom: List<CustomCategory>,
    used: List<String>,
    isIncome: Boolean,
    other: String
): List<String> {
    val (hidden, visible) = custom.filter { it.isIncome == isIncome }.partition { it.isHidden }
    val hiddenNames = hidden.map { it.name }.toSet()
    return (defaults + visible.map { it.name } + used.filter { it !in hiddenNames }).distinct()
        .filter { it.isNotBlank() && it != other && it != "অন্যান্য" } + other
}
