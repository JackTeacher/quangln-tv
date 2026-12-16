(function () {
  window.TVApp = window.TVApp || {};

  const CHANNELS = [
    {
      id: "vtv1", name: "VTV1 HD", short: "VTV1", group: "Quốc gia", color: "#dc2626",
      theme: "news", quality: "1080p", fps: 50, bitrate: 6.2, catchup: true, locked: false,
      epgNow: "Thời sự 12h & Tin tức trong ngày", epgNext: "Tài chính Kinh doanh chiều", progress: 64,
      ticker: "THỜI SỰ TRỰC TIẾP • ĐẨY MẠNH CHUYỂN ĐỔI SỐ Y TẾ & HẠ TẦNG QUỐC GIA • THỜI TIẾT NAM BỘ NẮNG NHẸ 31°C",
      streams: [
        { type: "hls", label: "CDN Chính (VN)", url: "https://cdn-live.vtv.example/vtv1/index.m3u8", latency: 42, headers: { Referer: "https://vtvgo.vn/" } },
        { type: "youtube", label: "YouTube Live 24/7", url: "https://youtube.com/@vtv24/live", latency: 68, headers: {} },
        { type: "hls", label: "Dự phòng iptv-org", url: "https://backup.iptv.example/vtv1_720.m3u8", latency: 135, headers: {} }
      ]
    },
    {
      id: "vtv2", name: "VTV2 Khoa giáo", short: "VTV2", group: "Quốc gia", color: "#16a34a",
      theme: "doc", quality: "1080p", fps: 50, bitrate: 5.4, catchup: true, locked: false,
      epgNow: "Khám phá Công nghệ AI & Robot", epgNext: "Sống khỏe mỗi ngày", progress: 42,
      ticker: "KHOA HỌC & ĐỜI SỐNG • ỨNG DỤNG TRÍ TUỆ NHÂN TẠO TRONG ĐỜI SỐNG HIỆN ĐẠI",
      streams: [
        { type: "hls", label: "CDN Chính (VN)", url: "https://cdn-live.vtv.example/vtv2/index.m3u8", latency: 48, headers: {} },
        { type: "hls", label: "Dự phòng 720p", url: "https://backup.iptv.example/vtv2.m3u8", latency: 120, headers: {} }
      ]
    },
    {
      id: "vtv3", name: "VTV3 Giải trí", short: "VTV3", group: "Giải trí", color: "#2563eb",
      theme: "cinema", quality: "1080p", fps: 50, bitrate: 6.8, catchup: true, locked: false,
      epgNow: "Đường lên đỉnh Olympia (Phát lại)", epgNext: "Phim truyện chiều đặc sắc", progress: 78,
      ticker: "VTV3 HD • GIẢI TRÍ CUỐI TUẦN • GAMESHOW & PHIM TRUYỆN ĐẶC SẮC",
      streams: [
        { type: "hls", label: "CDN Chính (VN)", url: "https://cdn-live.vtv.example/vtv3/index.m3u8", latency: 39, headers: { Referer: "https://vtvgo.vn/" } },
        { type: "hls", label: "Dự phòng Free-TV", url: "https://free-tv.example/vtv3.m3u8", latency: 112, headers: {} }
      ]
    },
    {
      id: "vtvcantho", name: "VTV Cần Thơ", short: "VTVCT", group: "Quốc gia", color: "#0891b2",
      theme: "news", quality: "1080p", fps: 50, bitrate: 5.1, catchup: true, locked: false,
      epgNow: "Miền Tây hôm nay", epgNext: "Ký sự sông nước Cửu Long", progress: 35,
      ticker: "VTV CẦN THƠ • NHỊP SỐNG ĐỒNG BẰNG SÔNG CỬU LONG • NÔNG SẢN XUẤT KHẨU TĂNG TRƯỞNG",
      streams: [
        { type: "hls", label: "CDN Miền Nam", url: "https://cdn-live.vtv.example/vtvct/index.m3u8", latency: 36, headers: {} },
        { type: "youtube", label: "YouTube Live", url: "https://youtube.com/@vtvcantho/live", latency: 72, headers: {} }
      ]
    },
    {
      id: "htv7", name: "HTV7 HD", short: "HTV7", group: "Giải trí", color: "#9333ea",
      theme: "cinema", quality: "1080p", fps: 50, bitrate: 6.1, catchup: true, locked: false,
      epgNow: "2 Ngày 1 Đêm - Phiên bản mở rộng", epgNext: "60 Giây chiều", progress: 51,
      ticker: "HTV7 HD • ĐÀI TRUYỀN HÌNH TP. HỒ CHÍ MINH • SHOW GIẢI TRÍ ĐỈNH CAO",
      streams: [
        { type: "hls", label: "HTV Direct CDN", url: "https://live.htv.example/htv7/master.m3u8", latency: 29, headers: { Referer: "https://hplus.com.vn/" } },
        { type: "youtube", label: "HTV Entertainment", url: "https://youtube.com/@htventertainment/live", latency: 61, headers: {} }
      ]
    },
    {
      id: "htv9", name: "HTV9 Tin tức", short: "HTV9", group: "Địa phương", color: "#db2777",
      theme: "news", quality: "1080p", fps: 50, bitrate: 5.3, catchup: true, locked: false,
      epgNow: "Nhịp sống Sài Gòn", epgNext: "Bản tin Đô thị Thông minh", progress: 82,
      ticker: "HTV9 • TIN TỨC TP. HỒ CHÍ MINH • TUYẾN METRO & GIAO THÔNG CỬA NGÕ THÔNG THOÁNG",
      streams: [
        { type: "hls", label: "HTV Direct CDN", url: "https://live.htv.example/htv9/master.m3u8", latency: 31, headers: {} },
        { type: "hls", label: "Backup ISP", url: "https://isp-iptv.example/htv9.m3u8", latency: 85, headers: {} }
      ]
    },
    {
      id: "htvsport", name: "HTV Thể Thao", short: "HTV TT", group: "Thể thao", color: "#ea580c",
      theme: "sports", quality: "4K", fps: 60, bitrate: 11.8, catchup: true, locked: false,
      epgNow: "TRỰC TIẾP: Vòng loại Bóng đá Khu vực", epgNext: "Bình luận sau trận đấu", progress: 58,
      ticker: "HTV THỂ THAO 4K60 • HIỆP 2 ĐANG DIỄN RA • KIỂM SOÁT BÓNG 58% - 42% • TỶ SỐ 2 - 1",
      streams: [
        { type: "hls", label: "4K Ultra CDN", url: "https://live.htv.example/sport4k/index.m3u8", latency: 26, headers: {} },
        { type: "hls", label: "1080p60 Backup", url: "https://live.htv.example/sport1080/index.m3u8", latency: 44, headers: {} },
        { type: "youtube", label: "HTV Sports Live", url: "https://youtube.com/@htvsports/live", latency: 65, headers: {} }
      ]
    },
    {
      id: "thvl1", name: "THVL1 HD", short: "THVL1", group: "Địa phương", color: "#0284c7",
      theme: "cinema", quality: "1080p", fps: 50, bitrate: 5.6, catchup: true, locked: false,
      epgNow: "Phim truyện: Duyên Kiếp", epgNext: "Bản tin Thời sự Vĩnh Long", progress: 27,
      ticker: "THVL1 HD • TRUYỀN HÌNH VĨNH LONG • PHIM VIỆT GIỜ VÀNG ĐẶC SẮC",
      streams: [
        { type: "hls", label: "THVLi Origin", url: "https://live.thvli.example/thvl1/index.m3u8", latency: 35, headers: { Referer: "https://thvli.vn/" } },
        { type: "youtube", label: "THVL Tổng Hợp", url: "https://youtube.com/@thvltonghop/live", latency: 59, headers: {} }
      ]
    },
    {
      id: "antv", name: "ANTV An ninh", short: "ANTV", group: "Tin tức", color: "#b91c1c",
      theme: "news", quality: "1080p", fps: 30, bitrate: 4.5, catchup: false, locked: false,
      epgNow: "An ninh Toàn cảnh", epgNext: "Hành trình phá án", progress: 70,
      ticker: "ANTV • CẢNH BÁO AN TOÀN KHÔNG GIAN MẠNG & PHÒNG CHỐNG LỪA ĐẢO TRỰC TUYẾN",
      streams: [
        { type: "youtube", label: "ANTV YouTube Live", url: "https://youtube.com/@antvtruyenhinhcongan/live", latency: 55, headers: {} },
        { type: "hls", label: "ANTV HLS", url: "https://live.antv.example/stream.m3u8", latency: 92, headers: {} }
      ]
    },
    {
      id: "qpvn", name: "QPVN Quốc phòng", short: "QPVN", group: "Tin tức", color: "#15803d",
      theme: "news", quality: "1080p", fps: 50, bitrate: 4.8, catchup: false, locked: false,
      epgNow: "Thời sự Quốc phòng", epgNext: "Khoa học Quân sự hiện đại", progress: 47,
      ticker: "TRUYỀN HÌNH QUỐC PHÒNG VIỆT NAM • BẢN TIN CHUYÊN ĐỀ BIỂN ĐẢO QUÊ HƯƠNG",
      streams: [
        { type: "hls", label: "QPVN CDN", url: "https://live.qpvn.example/index.m3u8", latency: 52, headers: {} }
      ]
    },
    {
      id: "vovtv", name: "VOV TV", short: "VOV", group: "Tin tức", color: "#0369a1",
      theme: "news", quality: "720p", fps: 30, bitrate: 3.6, catchup: false, locked: false,
      epgNow: "Góc nhìn VOV & Giao thông", epgNext: "Điểm báo chiều", progress: 53,
      ticker: "VOV TV • CẬP NHẬT GIAO THÔNG HÀ NỘI & TP.HCM THEO THỜI GIAN THỰC",
      streams: [
        { type: "hls", label: "VOV Direct", url: "https://live.vov.example/vovtv.m3u8", latency: 47, headers: {} },
        { type: "youtube", label: "VOV Live", url: "https://youtube.com/@vovtv/live", latency: 64, headers: {} }
      ]
    },
    {
      id: "cnn", name: "CNN International", short: "CNN", group: "Quốc tế", color: "#dc2626",
      theme: "finance", quality: "1080p", fps: 60, bitrate: 6.4, catchup: false, locked: false,
      epgNow: "Connect the World (Live)", epgNext: "Quest Means Business", progress: 38,
      ticker: "BREAKING • GLOBAL TECH MARKETS RALLY • AI INFRASTRUCTURE INVESTMENT HITS RECORD HIGH",
      streams: [
        { type: "hls", label: "Global Edge CDN", url: "https://fast-tv.example/cnn/master.m3u8", latency: 84, headers: {} },
        { type: "hls", label: "Free-TV Mirror", url: "https://free-tv.example/cnn_int.m3u8", latency: 142, headers: {} }
      ]
    },
    {
      id: "bbc", name: "BBC World News", short: "BBC", group: "Quốc tế", color: "#991b1b",
      theme: "news", quality: "1080p", fps: 50, bitrate: 5.9, catchup: false, locked: false,
      epgNow: "BBC World News Asia", epgNext: "Click - Tech Review", progress: 61,
      ticker: "BBC NEWS • ASIA PACIFIC BRIEFING • RENEWABLE ENERGY TRANSITION ACCELERATES",
      streams: [
        { type: "hls", label: "SG Edge Node", url: "https://fast-tv.example/bbc/master.m3u8", latency: 76, headers: {} },
        { type: "hls", label: "iptv-org Global", url: "https://iptv-org.example/bbc.m3u8", latency: 158, headers: {} }
      ]
    },
    {
      id: "bloomberg", name: "Bloomberg TV+", short: "BBG", group: "Quốc tế", color: "#4f46e5",
      theme: "finance", quality: "4K", fps: 60, bitrate: 9.2, catchup: false, locked: false,
      epgNow: "Bloomberg Markets: Asia", epgNext: "Bloomberg Technology", progress: 72,
      ticker: "VN-INDEX +1.24% • NASDAQ +0.92% • GOLD $2,740 • BTC $102,450 • USD/VND 25,380",
      streams: [
        { type: "youtube", label: "Bloomberg Originals", url: "https://youtube.com/@markets/live", latency: 58, headers: {} },
        { type: "hls", label: "FAST 4K Stream", url: "https://fast-tv.example/bloomberg4k.m3u8", latency: 88, headers: {} }
      ]
    },
    {
      id: "nhk", name: "NHK World Japan", short: "NHK", group: "Quốc tế", color: "#0f766e",
      theme: "doc", quality: "1080p", fps: 60, bitrate: 6.0, catchup: true, locked: false,
      epgNow: "NHK Newsline & Japanology", epgNext: "Trails to Oishii Tokyo", progress: 22,
      ticker: "NHK WORLD-JAPAN • LIVE FROM TOKYO • DESIGN & ARCHITECTURE SPECIAL",
      streams: [
        { type: "hls", label: "NHK Official HLS", url: "https://nhkwlive-ojp.akamaized.net/hls/live/2003459/nhkwlive-ojp-en/index.m3u8", latency: 63, headers: {} }
      ]
    },
    {
      id: "discovery", name: "Discovery Science", short: "DISC", group: "Khoa học", color: "#0369a1",
      theme: "doc", quality: "1080p", fps: 60, bitrate: 7.1, catchup: true, locked: false,
      epgNow: "How It's Made: Microchips", epgNext: "Mega Structures 2026", progress: 84,
      ticker: "DISCOVERY SCIENCE • BEHIND THE SILICON: INSIDE MODERN 2NM FAB ENGINEERING",
      streams: [
        { type: "hls", label: "FAST HD Stream", url: "https://fast-tv.example/discovery/index.m3u8", latency: 91, headers: {} }
      ]
    },
    {
      id: "cartoon", name: "Cartoon Network", short: "CN", group: "Thiếu nhi", color: "#0284c7",
      theme: "kids", quality: "1080p", fps: 60, bitrate: 5.5, catchup: true, locked: false,
      epgNow: "We Bare Bears - Tập đặc biệt", epgNext: "Tom & Jerry Classics", progress: 44,
      ticker: "CARTOON NETWORK • CHƯƠNG TRÌNH THIẾU NHI VUI NHỘN AN TOÀN CHO BÉ",
      streams: [
        { type: "hls", label: "Kids CDN HD", url: "https://fast-tv.example/cn/index.m3u8", latency: 74, headers: {} }
      ]
    },
    {
      id: "hbo", name: "Cinema Hits 18+", short: "CINE", group: "Phim truyện", color: "#7c3aed",
      theme: "cinema", quality: "4K", fps: 24, bitrate: 10.4, catchup: true, locked: true,
      epgNow: "Hành động Bom tấn (Khóa PIN 1234)", epgNext: "Khoa học Viễn tưởng Đêm khuya", progress: 31,
      ticker: "CINEMA 4K HDR • DOLBY DIGITAL 5.1 • NỘI DUNG CẦN MÃ PIN PHỤ HUYNH (1234)",
      streams: [
        { type: "hls", label: "Cinema 4K Origin", url: "https://fast-tv.example/cinema4k/index.m3u8", latency: 69, headers: {} }
      ]
    }
  ];

  const EPG_SLOTS = ["11:00 - 12:00", "12:00 - 13:00", "13:00 - 14:30 (Đang chiếu)", "14:30 - 16:00", "16:00 - 18:00"];

  const EPG_SCHEDULE = {
    vtv1: ["Chuyển động 24h trưa", "Thời sự 12h", "Tài chính Kinh doanh & Thời sự", "Ký sự Việt Nam", "Chiều cùng VTV1"],
    vtv3: ["Vui sống mỗi ngày", "Phim truyện trưa", "Đường lên đỉnh Olympia", "Phim truyện chiều", "Gameshow Giải trí"],
    htv7: ["Ăn sạch sống khỏe", "Bản tin trưa HTV", "2 Ngày 1 Đêm (Mở rộng)", "60 Giây chiều", "Phim truyền hình"],
    htvsport: ["Thể thao 365", "Tiền trận đấu", "LIVE: Vòng loại Bóng đá", "Bình luận sau trận", "Bản tin Thể thao tối"],
    thvl1: ["Ẩm thực Miền Tây", "Thời sự trưa", "Phim truyện: Duyên Kiếp", "Chuyện đời thường", "Cười xuyên Việt"],
    bloomberg: ["Daybreak Asia", "Bloomberg Open", "Bloomberg Markets: Asia", "Bloomberg Technology", "European Close"],
    cnn: ["CNN Newsroom", "Inside Africa", "Connect the World", "Quest Means Business", "The Lead"],
    nhk: ["Direct Talk", "NHK Newsline", "Japanology Plus", "Trails to Oishii Tokyo", "Science View"]
  };

  const MULTIVIEW_PRESETS = [
    { id: "news4", name: "Phòng Tin tức 4 Kênh", layout: 4, slots: ["vtv1", "htv9", "cnn", "bloomberg"], desc: "Theo dõi song song Thời sự VN & Tài chính Quốc tế" },
    { id: "sport2", name: "Thể thao & Thời sự (2 Ô)", layout: 2, slots: ["htvsport", "vtv1"], desc: "Vừa xem bóng đá 4K60 vừa theo dõi tin tức" },
    { id: "focus3", name: "1 Chính + 2 Phụ (3 Ô)", layout: 3, slots: ["htvsport", "vtv3", "bloomberg"], desc: "1 màn hình lớn trung tâm + 2 kênh giám sát bên phải" },
    { id: "family4", name: "Giải trí Gia đình (4 Ô)", layout: 4, slots: ["vtv3", "htv7", "thvl1", "cartoon"], desc: "Tổng hợp Gameshow, Phim Việt và Thiếu nhi" }
  ];

  const WEATHER_CITIES = {
    hcm: { name: "TP. Hồ Chí Minh", temp: 31, feels: 34, desc: "Nắng nhẹ, ít mây", humidity: 66, wind: "12 km/h", aqi: "Tốt (42)" },
    hn: { name: "Hà Nội", temp: 21, feels: 20, desc: "Se lạnh, trời khô ráo", humidity: 58, wind: "15 km/h", aqi: "Trung bình (78)" },
    dn: { name: "Đà Nẵng", temp: 26, feels: 27, desc: "Mây rải rác, gió biển", humidity: 72, wind: "18 km/h", aqi: "Tốt (31)" }
  };

  window.TVApp.DATA = {
    CHANNELS,
    EPG_SLOTS,
    EPG_SCHEDULE,
    MULTIVIEW_PRESETS,
    WEATHER_CITIES
  };
})();
