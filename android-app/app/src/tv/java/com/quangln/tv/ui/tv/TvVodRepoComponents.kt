package com.quangln.tv.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quangln.tv.core.vod.VodApiSource
import com.quangln.tv.core.vod.VodRepoSubscription
import com.quangln.tv.core.vod.VodSourceGroup
import com.quangln.tv.ui.theme.LocalQuanglnColors

@Composable
internal fun TvVodGroupFilterBar(
    allSources: List<VodApiSource>,
    selectedGroupId: String?,
    isKids: Boolean,
    onSelectGroup: (String?) -> Unit
) {
    val visibleGroups = remember(isKids) { VodSourceGroup.visibleGroups(isKids) }
    val countsByGroup = remember(allSources) {
        allSources.groupingBy { it.resolvedGroup.id }.eachCount()
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        item(key = "tv_grp_all") {
            TvFocusButton(
                label = "Tất cả (${allSources.size})",
                selected = selectedGroupId == null,
                onClick = { onSelectGroup(null) }
            )
        }
        items(visibleGroups, key = { "tv_grp_${it.id}" }) { grp ->
            val cnt = countsByGroup[grp.id] ?: 0
            if (cnt == 0 && selectedGroupId != grp.id) return@items
            val active = selectedGroupId == grp.id
            TvFocusButton(
                label = "${grp.shortLabel} ($cnt)",
                selected = active,
                onClick = { onSelectGroup(if (active) null else grp.id) }
            )
        }
    }
}

@Composable
internal fun TvVodSavedReposCard(
    savedRepos: List<VodRepoSubscription>,
    accent: Color,
    onImportSampleRepo: () -> Unit,
    onRefreshRepo: (VodRepoSubscription) -> Unit,
    onRemoveRepo: (String) -> Unit
) {
    val colors = LocalQuanglnColors.current
    M3Surface(
        color = colors.background950,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REPO ĐÃ ĐỒNG BỘ & MẪU (${savedRepos.size})",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                TvFocusButton(
                    label = "+ Nhập Repo mẫu QUANGLN",
                    onClick = onImportSampleRepo
                )
            }
            if (savedRepos.isEmpty()) {
                Text(
                    text = "Chưa có Repo đã lưu. Bạn có thể bấm \"+ Nhập Repo mẫu QUANGLN\" hoặc nhập Repo trên Mobile rồi gửi sang TV.",
                    color = colors.textSecondary,
                    fontSize = 11.5.sp
                )
            } else {
                savedRepos.forEach { repo ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = repo.name,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${repo.sourceCount} nguồn • ${repo.repoUrl}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TvFocusButton(label = "↻ Cập nhật", onClick = { onRefreshRepo(repo) })
                        TvFocusButton(label = "Xóa", onClick = { onRemoveRepo(repo.id) })
                    }
                }
            }
        }
    }
}
