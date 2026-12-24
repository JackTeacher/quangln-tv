package com.quangln.tv.core.vietsub

enum class DubbingVoiceCategory(val id: String, val label: String) {
    MULTI("multi", "Gói 5 giọng"),
    CINEMA("cinema", "Thuyết minh Phim"),
    STORY("story", "Kể chuyện / Cổ trang"),
    COMEDY("comedy", "Hài hước / Vui vẻ")
}

data class DubbingSpeakerOption(
    val voiceId: String,
    val packId: String,
    val speakerId: Int,
    val name: String,
    val isMale: Boolean,
    val category: DubbingVoiceCategory,
    val styleNote: String
)

data class DubbingVoicePack(
    val packId: String,
    val displayName: String,
    val description: String,
    val category: DubbingVoiceCategory,
    val sizeMb: Float,
    val onnxUrl: String,
    val configUrl: String,
    val minBytes: Long,
    val recommended: Boolean = false,
    val speakers: List<DubbingSpeakerOption>
)

/**
 * Curated catalog of clean, zero-API-key Vietnamese Piper/VITS ONNX voice packs.
 * Deliberately excludes celebrity-impersonation models for safe public distribution.
 */
object DubbingVoiceCatalog {
    private const val CAKE_BASE =
        "https://huggingface.co/CakeByVPBank/piper-pgl-v4-vi_VN-version39_epoch39/resolve/main"
    private const val VNHELLBOY_BASE =
        "https://huggingface.co/vnhellboy/vietnamese-piper-voices/resolve/main"
    private const val NGHITTS_BASE =
        "https://huggingface.co/ndkhanh/nghitts-copy/resolve/main/piper-tts"
    private const val NGHITTS_CFG = "$NGHITTS_BASE/config.json"

    val packs: List<DubbingVoicePack> = listOf(
        // 1. Multi-speaker pack (best for TV Boxes & low-RAM phones: 1 model = 5 distinct voices!)
        DubbingVoicePack(
            packId = "cake_5voices",
            displayName = "Gói 5 giọng Đa Nhân Vật (PGL v4)",
            description = "1 tệp duy nhất gồm 5 giọng Nam/Nữ/Trẻ/Tài liệu — nhẹ RAM nhất cho TV Box & đối thoại tự động",
            category = DubbingVoiceCategory.MULTI,
            sizeMb = 73.5f,
            onnxUrl = "$CAKE_BASE/vi_VN-csa-voice-piper-v3-medium.onnx",
            configUrl = "$CAKE_BASE/vi_VN-csa-voice-piper-v3-medium.onnx.json",
            minBytes = 50_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("cake_ngoclan", "cake_5voices", 0, "Ngọc Lan", false, DubbingVoiceCategory.CINEMA, "Nữ chính tâm lý / hiện đại"),
                DubbingSpeakerOption("cake_minhanh", "cake_5voices", 1, "Minh Anh", false, DubbingVoiceCategory.COMEDY, "Nữ trẻ / Anime / sôi nổi"),
                DubbingSpeakerOption("cake_quanghuy", "cake_5voices", 2, "Quang Huy", true, DubbingVoiceCategory.CINEMA, "Nam chính trầm ấm"),
                DubbingSpeakerOption("cake_thuha", "cake_5voices", 3, "Thu Hà", false, DubbingVoiceCategory.STORY, "Nữ điềm tĩnh / tài liệu"),
                DubbingSpeakerOption("cake_yennhi", "cake_5voices", 4, "Yến Nhi", false, DubbingVoiceCategory.CINEMA, "Nữ dịu dàng / tình cảm")
            )
        ),

        // 2. Cinema narration / Movie dubbing packs
        DubbingVoicePack(
            packId = "nghi_ngochuyen",
            displayName = "Ngọc Huyền (Thuyết minh & Review)",
            description = "Giọng nữ trong, cuốn hút — rất hợp thuyết minh & review phim chiếu rạp",
            category = DubbingVoiceCategory.CINEMA,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/ngochuyennew.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("nghi_ngochuyen", "nghi_ngochuyen", 0, "Ngọc Huyền", false, DubbingVoiceCategory.CINEMA, "Review / thuyết minh phim")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_deepman",
            displayName = "DeepMan (Bom tấn / Hành động)",
            description = "Giọng nam trầm dày kiểu trailer bom tấn, hành động & giật gân",
            category = DubbingVoiceCategory.CINEMA,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/deepman3909.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("nghi_deepman", "nghi_deepman", 0, "DeepMan", true, DubbingVoiceCategory.CINEMA, "Nam trầm bom tấn")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_calmwoman",
            displayName = "CalmWoman (Tâm lý / Tình cảm)",
            description = "Giọng nữ trầm ấm nhẹ nhàng cho phim tâm lý, chính kịch & tình cảm",
            category = DubbingVoiceCategory.CINEMA,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/calmwoman3688.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_calmwoman", "nghi_calmwoman", 0, "CalmWoman", false, DubbingVoiceCategory.CINEMA, "Nữ trầm ấm tâm lý")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_minhquang",
            displayName = "Minh Quang (Phim bộ dài tập)",
            description = "Giọng nam ấm áp, dễ nghe khi xem phim bộ nhiều tập liên tục",
            category = DubbingVoiceCategory.CINEMA,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/minhquang.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_minhquang", "nghi_minhquang", 0, "Minh Quang", true, DubbingVoiceCategory.CINEMA, "Nam ấm phim bộ")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_manhdung",
            displayName = "Mạnh Dũng (Hành động / Hình sự)",
            description = "Giọng nam khỏe khoắn, dứt khoát cho cảnh rượt đuổi & trinh thám",
            category = DubbingVoiceCategory.CINEMA,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/manhdung.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_manhdung", "nghi_manhdung", 0, "Mạnh Dũng", true, DubbingVoiceCategory.CINEMA, "Nam khỏe hình sự")
            )
        ),

        // 3. Storytelling / Ancient Wuxia / Documentary (vnhellboy + Ban Mai)
        DubbingVoicePack(
            packId = "vn_tramvang",
            displayName = "Trầm Vang (Cổ trang / Kể chuyện)",
            description = "Giọng nam Bắc trầm vang, đĩnh đạc — hợp kiếm hiệp, tiên hiệp, lịch sử",
            category = DubbingVoiceCategory.STORY,
            sizeMb = 60.6f,
            onnxUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-tramvang-medium/vi_VN-tramvang-medium.onnx",
            configUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-tramvang-medium/vi_VN-tramvang-medium.onnx.json",
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("vn_tramvang", "vn_tramvang", 0, "Trầm Vang", true, DubbingVoiceCategory.STORY, "Nam cổ trang / dẫn chuyện")
            )
        ),
        DubbingVoicePack(
            packId = "vn_altotram",
            displayName = "Alto Trầm (Nữ Bắc trầm ấm)",
            description = "Giọng nữ trầm giàu nội lực — hợp cổ trang, kịch tính & kể chuyện đêm",
            category = DubbingVoiceCategory.STORY,
            sizeMb = 60.6f,
            onnxUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-altotram-medium/vi_VN-altotram-medium.onnx",
            configUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-altotram-medium/vi_VN-altotram-medium.onnx.json",
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("vn_altotram", "vn_altotram", 0, "Alto Trầm", false, DubbingVoiceCategory.STORY, "Nữ trầm nội lực")
            )
        ),
        DubbingVoicePack(
            packId = "vn_diemdam",
            displayName = "Điềm Đạm (Nam hiện đại / Nhẹ nhàng)",
            description = "Giọng nam Bắc điềm tĩnh, mượt mà — hợp phim tâm lý, khoa học & đời thường",
            category = DubbingVoiceCategory.STORY,
            sizeMb = 60.6f,
            onnxUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-diemdam-medium/vi_VN-diemdam-medium.onnx",
            configUrl = "$VNHELLBOY_BASE/vits-piper-vi_VN-diemdam-medium/vi_VN-diemdam-medium.onnx.json",
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("vn_diemdam", "vn_diemdam", 0, "Điềm Đạm", true, DubbingVoiceCategory.STORY, "Nam Bắc điềm tĩnh")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_banmai",
            displayName = "Ban Mai (Tài liệu / Tin tức)",
            description = "Giọng nữ chuẩn Bắc rõ ràng cho phim tài liệu, kênh tin tức quốc tế",
            category = DubbingVoiceCategory.STORY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/banmai.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_banmai", "nghi_banmai", 0, "Ban Mai", false, DubbingVoiceCategory.STORY, "Nữ chuẩn Bắc tin tức")
            )
        ),

        // 4. Comedy / Lively / Sitcom / Anime
        DubbingVoicePack(
            packId = "nghi_minhkhang",
            displayName = "Minh Khang (Hài hước / Hoạt ngôn)",
            description = "Giọng nam hóm hỉnh, nhanh nhạy — rất hợp phim hài & review dí dỏm",
            category = DubbingVoiceCategory.COMEDY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/minhkhang.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("nghi_minhkhang", "nghi_minhkhang", 0, "Minh Khang", true, DubbingVoiceCategory.COMEDY, "Nam hóm hỉnh hoạt ngôn")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_maiphuong",
            displayName = "Mai Phương (Vui tươi / Nhí nhảnh)",
            description = "Giọng nữ tươi sáng, hoạt bát cho sitcom, hài gia đình & anime",
            category = DubbingVoiceCategory.COMEDY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/maiphuong.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("nghi_maiphuong", "nghi_maiphuong", 0, "Mai Phương", false, DubbingVoiceCategory.COMEDY, "Nữ vui tươi nhí nhảnh")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_yan",
            displayName = "Yan (Trẻ trung / Sitcom & Anime)",
            description = "Năng lượng tươi mới, bắt nhịp nhanh cho hoạt hình và phim hài trẻ",
            category = DubbingVoiceCategory.COMEDY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/yannew.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_yan", "nghi_yan", 0, "Yan", false, DubbingVoiceCategory.COMEDY, "Trẻ trung sôi nổi")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_lacphi",
            displayName = "Lạc Phi (Dí dỏm / Phóng khoáng)",
            description = "Chất giọng thoải mái, duyên dáng cho hài tình huống & thoại đời thường",
            category = DubbingVoiceCategory.COMEDY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/lacphi.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            speakers = listOf(
                DubbingSpeakerOption("nghi_lacphi", "nghi_lacphi", 0, "Lạc Phi", true, DubbingVoiceCategory.COMEDY, "Nam dí dỏm phóng khoáng")
            )
        ),
        DubbingVoicePack(
            packId = "nghi_duyoryx",
            displayName = "Duy Oryx (Siêu trầm / Hài mặt lạnh)",
            description = "Giọng nam siêu trầm độc đáo — hợp vai phản diện hài hước hoặc dẫn chuyện bí ẩn",
            category = DubbingVoiceCategory.COMEDY,
            sizeMb = 60.6f,
            onnxUrl = "$NGHITTS_BASE/duyoryx3175.onnx",
            configUrl = NGHITTS_CFG,
            minBytes = 40_000_000L,
            recommended = true,
            speakers = listOf(
                DubbingSpeakerOption("nghi_duyoryx", "nghi_duyoryx", 0, "Duy Oryx", true, DubbingVoiceCategory.COMEDY, "Nam siêu trầm hài/phản diện")
            )
        )
    )

    private val packById: Map<String, DubbingVoicePack> = packs.associateBy { it.packId }
    private val speakersAll: List<DubbingSpeakerOption> = packs.flatMap { it.speakers }
    private val speakerById: Map<String, DubbingSpeakerOption> = speakersAll.associateBy { it.voiceId }

    fun findPack(packId: String): DubbingVoicePack? = packById[packId]
    fun findSpeaker(voiceId: String): DubbingSpeakerOption? = speakerById[voiceId]
    fun allSpeakers(): List<DubbingSpeakerOption> = speakersAll
    fun recommendedPacks(): List<DubbingVoicePack> = packs.filter { it.recommended }
}
