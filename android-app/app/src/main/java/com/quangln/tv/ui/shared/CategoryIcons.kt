package com.quangln.tv.ui.shared

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector

fun iconForGroup(group: String): ImageVector = when {
    group.contains("Quốc gia", true) || group.equals("HTV", true) -> Icons.Rounded.LiveTv
    group.contains("Phim", true) -> Icons.Rounded.LocalMovies
    group.contains("Âm nhạc", true) -> Icons.Rounded.MusicNote
    group.contains("Khoa học", true) || group.contains("Công nghệ", true) -> Icons.Rounded.Science
    group.contains("Giải trí", true) || group.contains("Hài", true) || group.contains("Thư giãn", true) -> Icons.Rounded.Movie
    group.contains("Địa phương", true) -> Icons.Rounded.LocationCity
    group.contains("Tin", true) || group.contains("Chính luận", true) || group.contains("Thời tiết", true) -> Icons.Rounded.Newspaper
    group.contains("Thể thao", true) -> Icons.Rounded.SportsSoccer
    group.contains("Thiếu nhi", true) || group.contains("Hoạt hình", true) -> Icons.Rounded.ChildCare
    group.contains("Ẩm thực", true) -> Icons.Rounded.Restaurant
    group.contains("Mua sắm", true) -> Icons.Rounded.ShoppingBag
    group.contains("Giáo dục", true) -> Icons.Rounded.School
    group.contains("Kinh tế", true) -> Icons.Rounded.AccountBalance
    group.contains("Khám phá", true) || group.contains("Du lịch", true) -> Icons.Rounded.Explore
    group.contains("Văn hóa", true) || group.contains("Tôn giáo", true) || group.contains("Đời sống", true) || group.contains("Gia đình", true) -> Icons.Rounded.TheaterComedy
    group.contains("Nhật", true) || group.contains("Hàn", true) || group.contains("Thái", true) || group.contains("Trung", true) -> Icons.Rounded.Public
    group.contains("Quốc tế", true) -> Icons.Rounded.Language
    else -> Icons.Rounded.Tv
}
