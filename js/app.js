(function () {
  const { CHANNELS, EPG_SLOTS, EPG_SCHEDULE, MULTIVIEW_PRESETS, WEATHER_CITIES } = window.TVApp.DATA;
  const { drawBroadcastFrame, captureSnapshot } = window.TVApp.PLAYER;

  // ================= APPLICATION STATE =================
  const state = {
    channels: CHANNELS.map(c => ({ ...c, streams: c.streams.map(s => ({ ...s })) })),
    device: "desktop",        // desktop | tablet | phone | tv
    view: "live",             // live | multiview | epg | vault | settings
    layout: 1,                // 1 | 2 | 3 | 4
    activeSlot: 0,
    slots: [
      { channelId: "vtv1", streamIdx: 0, paused: false, timeshiftOffset: 0, failoverPhase: null, recording: false, recSeconds: 0 },
      { channelId: "htvsport", streamIdx: 0, paused: false, timeshiftOffset: 0, failoverPhase: null, recording: false, recSeconds: 0 },
      { channelId: "bloomberg", streamIdx: 0, paused: false, timeshiftOffset: 0, failoverPhase: null, recording: false, recSeconds: 0 },
      { channelId: "htv7", streamIdx: 0, paused: false, timeshiftOffset: 0, failoverPhase: null, recording: false, recSeconds: 0 }
    ],
    showNerds: false,
    audioOnly: false,
    listMode: "list",         // list | grid
    searchQuery: "",
    selectedGroup: "Tất cả",
    favorites: new Set(["vtv1", "vtv3", "htvsport", "htv7", "bloomberg"]),
    recentIds: ["vtv1", "htvsport", "vtv3", "htv7"],
    reminders: [],
    recordings: [
      { id: "rec_init_1", channel: "HTV Thể Thao", title: "Highlight Vòng loại Bóng đá (4K)", duration: "18:42", sizeMb: 412, time: "Hôm nay, 10:15" },
      { id: "rec_init_2", channel: "VTV1 HD", title: "Thời sự 12h (Full HD)", duration: "30:00", sizeMb: 285, time: "Hôm nay, 12:00" }
    ],
    snapshots: [],
    notes: [
      { id: "n1", channel: "HTV Thể Thao", time: "13:12", text: "Phút 74: Bàn thắng nâng tỷ số 2-1, nguồn 4K60 rất mượt." },
      { id: "n2", channel: "VTV1 HD", time: "12:25", text: "Ghi nhớ tin chuyển đổi số y tế & lịch phát sóng chiều." }
    ],
    logs: [
      { time: "13:30:02", level: "ok", msg: "[Pipeline] Đã đồng bộ channels.json (18 kênh sống, 0 link chết)." },
      { time: "13:30:04", level: "ok", msg: "[Media3] Khởi tạo ExoPlayer + DefaultLoadControl (Fail-Fast 4.0s)." }
    ],
    settings: {
      failFastSec: 4,
      bufferProfile: "balanced",
      hwDecode: true,
      parentalPin: "1234",
      pinUnlocked: false,
      accent: "cyan",
      sleepMinutes: 0,
      sleepRemainingSec: 0,
      city: "hcm"
    },
    tvFocusIndex: 0,
    telemetryHistory: Array.from({ length: 30 }, () => 5.5 + Math.random() * 1.4),
    zCounter: 210,
    tick: 0
  };

  // ================= HELPERS =================
  function $(id) { return document.getElementById(id); }

  function normalizeVN(str) {
    return (str || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/đ/g, "d").replace(/Đ/g, "D").toLowerCase();
  }

  function getChannel(id) {
    return state.channels.find(c => c.id === id) || state.channels[0];
  }

  function getActiveChannel() {
    return getChannel(state.slots[state.activeSlot].channelId);
  }

  function addLog(msg, level = "ok") {
    const time = new Date().toLocaleTimeString("vi-VN");
    state.logs.unshift({ time, level, msg });
    if (state.logs.length > 60) state.logs.pop();
    renderLogs();
  }

  function toast(msg, type = "info") {
    const stack = $("toastStack");
    if (!stack) return;
    const el = document.createElement("div");
    el.className = "toast-item";
    if (type === "warn") el.style.borderLeftColor = "#f59e0b";
    if (type === "err") el.style.borderLeftColor = "#ef4444";
    if (type === "ok") el.style.borderLeftColor = "#10b981";
    el.textContent = msg;
    stack.appendChild(el);
    setTimeout(() => {
      el.style.opacity = "0";
      el.style.transform = "translateX(24px)";
      el.style.transition = "all 0.25s";
      setTimeout(() => el.remove(), 260);
    }, 3200);
  }

  // ================= RENDER VIDEO GRID (MULTI-WINDOW) =================
  function renderVideoGrid() {
    const grid = $("videoGrid");
    if (!grid) return;
    grid.className = `video-grid layout-${state.layout}`;
    grid.innerHTML = "";

    for (let i = 0; i < state.layout; i++) {
      const s = state.slots[i];
      const ch = getChannel(s.channelId);
      const stream = ch.streams[s.streamIdx] || ch.streams[0];
      const isActive = i === state.activeSlot;

      const slotEl = document.createElement("div");
      slotEl.className = `video-slot ${isActive ? "active-audio" : ""} ${state.layout === 1 ? "show-controls" : ""}`;
      slotEl.dataset.slot = i;

      slotEl.innerHTML = `
        <canvas id="slotCanvas_${i}" width="720" height="405"></canvas>
        <div class="slot-overlay-top">
          <div class="slot-ch-pill">
            <span style="display:inline-block;width:8px;height:8px;border-radius:50%;background:${ch.color}"></span>
            <span>Ô ${i + 1}: ${ch.name}</span>
            <span class="slot-badge ${stream.type === "youtube" ? "badge-yt" : "badge-hls"}">
              ${stream.type === "youtube" ? "YT LIVE" : "HLS"} #${s.streamIdx + 1}
            </span>
            ${ch.quality === "4K" ? '<span class="slot-badge badge-4k">4K60</span>' : ""}
            ${s.recording ? `<span class="slot-badge badge-rec">● REC ${formatSec(s.recSeconds)}</span>` : ""}
          </div>
          <div class="ctrl-cluster">
            ${isActive ? '<span class="slot-badge" style="background:rgba(34,211,238,0.2);color:#22d3ee">🔊 Đang nghe</span>' : '<span class="slot-badge" style="background:rgba(148,163,184,0.18);color:#94a3b8">🔇 Tắt tiếng</span>'}
          </div>
        </div>

        ${state.showNerds && isActive ? `
          <div class="nerds-box" id="nerdsBox_${i}">
            <div><span class="k">Engine:</span> Media3 ExoPlayer 1.5.1 (${state.settings.hwDecode ? "HW" : "SW"})</div>
            <div><span class="k">Stream:</span> ${stream.label} (${stream.type.toUpperCase()})</div>
            <div><span class="k">Res/FPS:</span> ${ch.quality} @ ${ch.fps}fps • H.264/HEVC</div>
            <div><span class="k">Bitrate:</span> <span id="nerdsBr_${i}">${ch.bitrate.toFixed(1)}</span> Mbps • Ping: ${stream.latency}ms</div>
            <div><span class="k">Buffer:</span> <span id="nerdsBuf_${i}">4.8</span>s • Dropped: 0 frames</div>
          </div>
        ` : ""}

        <div class="slot-overlay-bottom">
          <div class="slot-controls-row">
            <div class="ctrl-cluster">
              <button class="icon-btn" data-action="playpause" data-slot="${i}" title="Tạm dừng / Phát">${s.paused ? "▶" : "⏸"}</button>
              <button class="icon-btn" data-action="back10" data-slot="${i}" title="Lùi 10 giây">-10s</button>
              <button class="icon-btn" data-action="liveedge" data-slot="${i}" title="Về trực tiếp">● LIVE</button>
              <button class="icon-btn" data-action="nextsrc" data-slot="${i}" title="Đổi nguồn dự phòng">↻ Nguồn ${s.streamIdx + 1}/${ch.streams.length}</button>
            </div>
            <div class="ctrl-cluster">
              <button class="icon-btn ${s.recording ? "active" : ""}" data-action="record" data-slot="${i}" title="Ghi hình DVR">● REC</button>
              <button class="icon-btn" data-action="snapshot" data-slot="${i}" title="Chụp khung hình PNG">📷</button>
              <button class="icon-btn" data-action="failover" data-slot="${i}" title="Test Auto-Failover">⚡ Lỗi</button>
              ${state.layout > 1 ? `<button class="icon-btn" data-action="solo" data-slot="${i}" title="Phóng to riêng ô này">⤢</button>` : ""}
            </div>
          </div>
        </div>
      `;

      slotEl.addEventListener("click", (e) => {
        const btn = e.target.closest("button[data-action]");
        if (btn) {
          e.stopPropagation();
          handleSlotAction(Number(btn.dataset.slot), btn.dataset.action);
          return;
        }
        if (state.activeSlot !== i) {
          state.activeSlot = i;
          renderVideoGrid();
          renderPlayerStatusBar();
          renderChannelList();
          toast(`Đã chuyển âm thanh & điều khiển sang Ô ${i + 1} (${ch.name})`);
        }
      });

      grid.appendChild(slotEl);
    }
    renderPlayerStatusBar();
  }

  function handleSlotAction(slotIdx, action) {
    const s = state.slots[slotIdx];
    const ch = getChannel(s.channelId);
    state.activeSlot = slotIdx;

    if (action === "playpause") {
      s.paused = !s.paused;
      renderVideoGrid();
    } else if (action === "back10") {
      s.timeshiftOffset = Math.max(-180, s.timeshiftOffset - 10);
      toast(`Timeshift Ô ${slotIdx + 1}: lùi về ${s.timeshiftOffset}s`);
    } else if (action === "liveedge") {
      s.timeshiftOffset = 0;
      toast(`Đã đồng bộ về mép phát trực tiếp (LIVE)`);
    } else if (action === "nextsrc") {
      if (ch.streams.length <= 1) {
        toast(`${ch.name} hiện chỉ có 1 nguồn khả dụng`, "warn");
        return;
      }
      s.streamIdx = (s.streamIdx + 1) % ch.streams.length;
      const ns = ch.streams[s.streamIdx];
      addLog(`[Manual Switch] ${ch.name} → ${ns.label} (${ns.latency}ms)`, "ok");
      toast(`Đã chuyển ${ch.name} sang ${ns.label}`, "ok");
      renderVideoGrid();
    } else if (action === "failover") {
      triggerFailover(slotIdx);
    } else if (action === "record") {
      toggleRecording(slotIdx);
    } else if (action === "snapshot") {
      takeSnapshot(slotIdx);
    } else if (action === "solo") {
      state.slots[0] = { ...s };
      state.activeSlot = 0;
      setLayout(1);
      toast(`Phóng to toàn khung: ${ch.name}`);
    }
  }

  function triggerFailover(slotIdx = state.activeSlot) {
    const s = state.slots[slotIdx];
    const ch = getChannel(s.channelId);
    if (s.failoverPhase) return;

    const oldIdx = s.streamIdx;
    const nextIdx = (oldIdx + 1) % ch.streams.length;
    const timeoutMs = state.settings.failFastSec * 1000;

    s.failoverPhase = `Timeout ${state.settings.failFastSec}s • HTTP 503 từ Nguồn #${oldIdx + 1}`;
    addLog(`[Watchdog] Ô ${slotIdx + 1} (${ch.name}) lỗi HTTP 503 ở Nguồn #${oldIdx + 1}. Kích hoạt Fail-Fast (${state.settings.failFastSec}s)...`, "warn");
    toast(`⚠ Phát hiện đứt luồng ${ch.name} — Đang tự chuyển sang Nguồn #${nextIdx + 1}...`, "warn");

    setTimeout(() => {
      s.failoverPhase = `Đang nạp manifest Nguồn #${nextIdx + 1} (${ch.streams[nextIdx].label})...`;
    }, Math.min(1100, timeoutMs / 2));

    setTimeout(() => {
      s.streamIdx = nextIdx;
      s.failoverPhase = null;
      addLog(`[Auto-Failover OK] ${ch.name} khôi phục mượt trên ${ch.streams[nextIdx].label} (${ch.streams[nextIdx].latency}ms).`, "ok");
      toast(`✅ Auto-Failover thành công: ${ch.name} (${ch.streams[nextIdx].label})`, "ok");
      renderVideoGrid();
    }, Math.min(2400, timeoutMs));
  }

  function toggleRecording(slotIdx = state.activeSlot) {
    const s = state.slots[slotIdx];
    const ch = getChannel(s.channelId);
    if (!s.recording) {
      s.recording = true;
      s.recSeconds = 0;
      addLog(`[DVR] Bắt đầu ghi hình ${ch.name} — ${ch.epgNow}`, "ok");
      toast(`🔴 Đang ghi hình DVR: ${ch.name}`, "ok");
    } else {
      s.recording = false;
      const dur = formatSec(Math.max(5, s.recSeconds));
      const sizeMb = Math.max(4, Math.round((Math.max(5, s.recSeconds) * ch.bitrate) / 8));
      state.recordings.unshift({
        id: "rec_" + Date.now(),
        channel: ch.name,
        title: ch.epgNow,
        duration: dur,
        sizeMb,
        time: "Vừa xong (" + new Date().toLocaleTimeString("vi-VN") + ")"
      });
      addLog(`[DVR] Đã lưu bản ghi ${ch.name} (${dur} • ${sizeMb} MB)`, "ok");
      toast(`💾 Đã lưu bản ghi DVR: ${ch.name} (${sizeMb} MB)`, "ok");
      renderDvrWindow();
      renderVaultView();
    }
    renderVideoGrid();
  }

  function takeSnapshot(slotIdx = state.activeSlot) {
    const canvas = $(`slotCanvas_${slotIdx}`);
    const ch = getChannel(state.slots[slotIdx].channelId);
    const snap = captureSnapshot(canvas, ch);
    if (snap) {
      state.snapshots.unshift(snap);
      addLog(`[Snapshot] Đã chụp khung hình ${ch.name} lúc ${snap.time}`, "ok");
      toast(`📷 Đã chụp ảnh ${ch.name} — Xem trong Kho cá nhân hoặc cửa sổ Ghi chú!`, "ok");
      renderNotesWindow();
      renderVaultView();
    }
  }

  function formatSec(sec) {
    const m = String(Math.floor(sec / 60)).padStart(2, "0");
    const s = String(sec % 60).padStart(2, "0");
    return `${m}:${s}`;
  }

  // ================= PLAYER STATUS BAR =================
  function renderPlayerStatusBar() {
    const ch = getActiveChannel();
    const s = state.slots[state.activeSlot];
    const stream = ch.streams[s.streamIdx] || ch.streams[0];
    $("nowAvatar").style.background = ch.color;
    $("nowAvatar").textContent = ch.short;
    $("nowTitle").textContent = `${ch.name} — ${ch.epgNow}`;
    $("nowSub").textContent = `Ô ${state.activeSlot + 1}/${state.layout} • ${stream.label} (${stream.latency}ms) • Tiếp theo: ${ch.epgNext}`;

    // Sync Audio-Only bar
    $("audioBarTitle").textContent = `${ch.name} • ${ch.epgNow}`;
  }

  // ================= CHANNEL LIST =================
  function getFilteredChannels() {
    const q = normalizeVN(state.searchQuery.trim());
    return state.channels.filter(c => {
      const okGroup = state.selectedGroup === "Tất cả" ||
        (state.selectedGroup === "★ Yêu thích" ? state.favorites.has(c.id) : c.group === state.selectedGroup);
      const okQuery = !q || normalizeVN(c.name).includes(q) || normalizeVN(c.epgNow).includes(q) || normalizeVN(c.group).includes(q);
      return okGroup && okQuery;
    });
  }

  function renderGroupChips() {
    const groups = ["Tất cả", "★ Yêu thích", ...new Set(state.channels.map(c => c.group))];
    const wrap = $("groupChips");
    wrap.innerHTML = groups.map(g => `
      <button class="chip ${g === state.selectedGroup ? "active" : ""}" data-group="${g}">${g}</button>
    `).join("");
    wrap.querySelectorAll(".chip").forEach(btn => {
      btn.onclick = () => {
        state.selectedGroup = btn.dataset.group;
        state.tvFocusIndex = 0;
        renderGroupChips();
        renderChannelList();
      };
    });
  }

  function renderChannelList() {
    const list = $("channelList");
    const items = getFilteredChannels();
    list.className = `channel-list-scroll ${state.listMode === "grid" ? "grid-mode" : ""}`;
    const activeChId = state.slots[state.activeSlot].channelId;

    if (!items.length) {
      list.innerHTML = `<div style="padding:24px;text-align:center;color:var(--text-400)">Không tìm thấy kênh phù hợp.</div>`;
      return;
    }

    list.innerHTML = items.map((ch, idx) => {
      const isPlaying = ch.id === activeChId;
      const isFav = state.favorites.has(ch.id);
      const isFocused = state.device === "tv" && idx === state.tvFocusIndex;
      return `
        <div class="channel-card ${isPlaying ? "playing" : ""} ${isFocused ? "tv-focused" : ""}" data-chid="${ch.id}">
          <div class="ch-avatar" style="background:${ch.color}">${ch.short}</div>
          <div class="ch-info">
            <div class="ch-name">
              <span>${ch.name}</span>
              ${ch.locked ? '<span title="Khóa trẻ em">🔒</span>' : ""}
              ${ch.quality === "4K" ? '<span class="slot-badge badge-4k">4K</span>' : ""}
            </div>
            <div class="ch-epg">${ch.epgNow}</div>
            <div class="ch-prog-bar"><div class="ch-prog-fill" style="width:${ch.progress}%"></div></div>
          </div>
          <button class="fav-star ${isFav ? "active" : ""}" data-fav="${ch.id}" title="Yêu thích">${isFav ? "★" : "☆"}</button>
        </div>
      `;
    }).join("");

    list.querySelectorAll(".channel-card").forEach(card => {
      card.onclick = (e) => {
        const favBtn = e.target.closest("button[data-fav]");
        if (favBtn) {
          e.stopPropagation();
          toggleFavorite(favBtn.dataset.fav);
          return;
        }
        selectChannel(card.dataset.chid);
      };
    });
  }

  function selectChannel(chId) {
    const ch = getChannel(chId);
    if (ch.locked && !state.settings.pinUnlocked) {
      openPinModal(chId);
      return;
    }
    const s = state.slots[state.activeSlot];
    s.channelId = ch.id;
    s.streamIdx = 0;
    s.paused = false;
    s.timeshiftOffset = 0;
    s.failoverPhase = null;

    state.recentIds = [ch.id, ...state.recentIds.filter(id => id !== ch.id)].slice(0, 8);
    addLog(`[Play] Ô ${state.activeSlot + 1} mở ${ch.name} (${ch.streams[0].label})`, "ok");
    renderVideoGrid();
    renderChannelList();
    renderVaultView();
  }

  function toggleFavorite(chId) {
    if (state.favorites.has(chId)) {
      state.favorites.delete(chId);
      toast(`Đã bỏ khỏi Yêu thích: ${getChannel(chId).name}`);
    } else {
      state.favorites.add(chId);
      toast(`★ Đã lưu Yêu thích: ${getChannel(chId).name}`, "ok");
    }
    renderChannelList();
    renderVaultView();
  }

  // ================= PIN MODAL =================
  let pendingLockedChannelId = null;
  function openPinModal(chId) {
    pendingLockedChannelId = chId;
    $("pinInput").value = "";
    $("pinModal").classList.add("open");
    $("pinInput").focus();
  }

  // ================= MULTI-VIEW STUDIO VIEW =================
  function renderMultiViewStudio() {
    const presetsEl = $("presetGrid");
    presetsEl.innerHTML = MULTIVIEW_PRESETS.map(p => `
      <div class="card-panel" style="display:flex;flex-direction:column;gap:8px">
        <div style="display:flex;justify-content:space-between;align-items:center">
          <strong style="color:var(--accent)">${p.name}</strong>
          <span class="slot-badge badge-hls">${p.layout} cửa sổ</span>
        </div>
        <div style="font-size:11.5px;color:var(--text-400)">${p.desc}</div>
        <div style="font-size:11px;color:var(--text-200)">Kênh: ${p.slots.map(id => getChannel(id).short).join(" • ")}</div>
        <button class="btn-primary" data-preset="${p.id}" style="margin-top:auto">Kích hoạt Preset này</button>
      </div>
    `).join("");

    presetsEl.querySelectorAll("button[data-preset]").forEach(btn => {
      btn.onclick = () => {
        const p = MULTIVIEW_PRESETS.find(x => x.id === btn.dataset.preset);
        p.slots.forEach((cid, i) => {
          state.slots[i].channelId = cid;
          state.slots[i].streamIdx = 0;
        });
        state.activeSlot = 0;
        setLayout(p.layout);
        switchView("live");
        toast(`Đã nạp cấu hình: ${p.name}`, "ok");
      };
    });

    // Slot assignment selectors
    const assignEl = $("slotAssignGrid");
    assignEl.innerHTML = state.slots.map((s, idx) => `
      <div class="card-panel">
        <div class="form-label" style="margin-bottom:6px">Cửa sổ video #${idx + 1} ${idx === state.activeSlot ? "(Đang phát tiếng 🔊)" : ""}</div>
        <select class="select-field" style="width:100%" data-assign-slot="${idx}">
          ${state.channels.map(c => `<option value="${c.id}" ${c.id === s.channelId ? "selected" : ""}>${c.name} (${c.group})</option>`).join("")}
        </select>
      </div>
    `).join("");

    assignEl.querySelectorAll("select[data-assign-slot]").forEach(sel => {
      sel.onchange = () => {
        const idx = Number(sel.dataset.assignSlot);
        state.slots[idx].channelId = sel.value;
        state.slots[idx].streamIdx = 0;
        renderVideoGrid();
        toast(`Đã gán Ô ${idx + 1} → ${getChannel(sel.value).name}`);
      };
    });
  }

  // ================= EPG TIMELINE VIEW =================
  function renderEpgView() {
    const wrap = $("epgTimeline");
    const keys = Object.keys(EPG_SCHEDULE);
    let html = `<div class="epg-row epg-head">
      <div class="epg-cell">Kênh phát sóng</div>
      ${EPG_SLOTS.map(s => `<div class="epg-cell">${s}</div>`).join("")}
    </div>`;

    keys.forEach(cid => {
      const ch = getChannel(cid);
      const progs = EPG_SCHEDULE[cid];
      html += `<div class="epg-row">
        <div class="epg-cell" style="flex-direction:row;align-items:center;gap:8px;background:rgba(2,6,23,0.45)">
          <div class="ch-avatar" style="background:${ch.color};width:30px;height:30px;font-size:10px">${ch.short}</div>
          <div>
            <div style="font-weight:700;font-size:12px">${ch.name}</div>
            <div style="font-size:10px;color:var(--text-400)">${ch.catchup ? "Hỗ trợ Xem lại" : "Trực tiếp"}</div>
          </div>
        </div>
        ${progs.map((title, idx) => {
          const isPast = idx < 2;
          const isNow = idx === 2;
          const remKey = `${cid}_${idx}`;
          const hasRem = state.reminders.some(r => r.key === remKey);
          return `
            <div class="epg-cell ${isNow ? "is-now" : ""}">
              <div class="epg-prog-title">${title}</div>
              <div class="epg-prog-meta">
                <span>${isNow ? "● Đang chiếu" : isPast ? "Đã phát" : "Sắp chiếu"}</span>
                ${isNow ? `<button class="icon-btn" data-epg-watch="${cid}">Xem ngay</button>` : ""}
                ${isPast && ch.catchup ? `<button class="icon-btn" data-epg-catchup="${cid}" data-title="${title}">↺ Xem lại</button>` : ""}
                ${!isPast && !isNow ? `<button class="icon-btn ${hasRem ? "active" : ""}" data-epg-remind="${remKey}" data-ch="${ch.name}" data-title="${title}" data-slot="${EPG_SLOTS[idx]}">${hasRem ? "🔔 Đã đặt" : "🔔 Nhắc"}</button>` : ""}
              </div>
            </div>
          `;
        }).join("")}
      </div>`;
    });

    wrap.innerHTML = html;

    wrap.querySelectorAll("button[data-epg-watch]").forEach(b => {
      b.onclick = () => { selectChannel(b.dataset.epgWatch); switchView("live"); };
    });
    wrap.querySelectorAll("button[data-epg-catchup]").forEach(b => {
      b.onclick = () => {
        selectChannel(b.dataset.epgCatchup);
        state.slots[state.activeSlot].timeshiftOffset = -120;
        switchView("live");
        toast(`↺ Đang phát lại (Catch-up): ${b.dataset.title}`, "ok");
      };
    });
    wrap.querySelectorAll("button[data-epg-remind]").forEach(b => {
      b.onclick = () => {
        const key = b.dataset.epgRemind;
        const exists = state.reminders.findIndex(r => r.key === key);
        if (exists >= 0) {
          state.reminders.splice(exists, 1);
          toast("Đã hủy lời nhắc chương trình");
        } else {
          state.reminders.push({ key, ch: b.dataset.ch, title: b.dataset.title, slot: b.dataset.slot });
          toast(`🔔 Đã đặt nhắc: ${b.dataset.title} (${b.dataset.ch})`, "ok");
        }
        renderEpgView();
        renderVaultView();
      };
    });
  }

  // ================= VAULT VIEW (FAV / DVR / SNAPSHOTS / REMINDERS) =================
  function renderVaultView() {
    // Favorites
    const favs = state.channels.filter(c => state.favorites.has(c.id));
    $("vaultFavList").innerHTML = favs.map(c => `
      <div class="channel-card" data-open-ch="${c.id}">
        <div class="ch-avatar" style="background:${c.color}">${c.short}</div>
        <div class="ch-info">
          <div class="ch-name">${c.name}</div>
          <div class="ch-epg">${c.epgNow}</div>
        </div>
        <button class="btn-outline" data-open-ch="${c.id}">Phát</button>
      </div>
    `).join("") || `<div style="color:var(--text-400)">Chưa ghim kênh yêu thích nào.</div>`;

    $("vaultFavList").querySelectorAll("[data-open-ch]").forEach(el => {
      el.onclick = () => { selectChannel(el.dataset.openCh); switchView("live"); };
    });

    // DVR Recordings
    $("vaultDvrList").innerHTML = state.recordings.map(r => `
      <div class="setting-row">
        <div>
          <div style="font-weight:700">${r.title}</div>
          <div style="font-size:11px;color:var(--text-400)">${r.channel} • ${r.duration} • ${r.sizeMb} MB • ${r.time}</div>
        </div>
        <button class="btn-outline" onclick="alert('Phát lại bản ghi DVR cục bộ: ${r.title} (${r.sizeMb} MB)')">▶ Phát</button>
      </div>
    `).join("");

    // Snapshots
    $("vaultSnapGrid").innerHTML = state.snapshots.length
      ? state.snapshots.map(sn => `
        <div class="card-panel" style="padding:8px">
          <img src="${sn.dataUrl}" style="width:100%;border-radius:8px;border:1px solid var(--border);margin-bottom:6px" alt="${sn.channelName}">
          <div style="font-weight:700;font-size:12px">${sn.channelName}</div>
          <div style="font-size:10.5px;color:var(--text-400);margin-bottom:6px">${sn.time} • ${sn.program}</div>
          <a href="${sn.dataUrl}" download="snapshot_${sn.id}.png" class="btn-primary" style="text-decoration:none;width:100%;font-size:11px;padding:6px">⬇ Tải ảnh PNG</a>
        </div>
      `).join("")
      : `<div style="color:var(--text-400);font-size:12px">Chưa có ảnh chụp màn hình nào. Bấm nút 📷 ngay trên khung phát video để chụp ảnh PNG thật!</div>`;

    // Reminders
    $("vaultRemList").innerHTML = state.reminders.length
      ? state.reminders.map(r => `<div class="setting-row"><div><strong>${r.title}</strong><div style="font-size:11px;color:var(--text-400)">${r.ch} • ${r.slot}</div></div><span class="slot-badge badge-hls">Đang chờ</span></div>`).join("")
      : `<div style="color:var(--text-400);font-size:12px">Chưa có lịch nhắc nào. Mở tab Lịch chiếu EPG để đặt nhắc.</div>`;
  }

  // ================= LOGS =================
  function renderLogs() {
    const html = state.logs.map(l => `
      <div class="log-line">
        <span class="log-time">[${l.time}]</span>
        <span class="log-${l.level}">${l.msg}</span>
      </div>
    `).join("");
    if ($("settingsLogBox")) $("settingsLogBox").innerHTML = html;
    if ($("telemetryLogBox")) $("telemetryLogBox").innerHTML = html;
  }

  // ================= FLOATING UTILITY WINDOWS =================
  function toggleFloatWin(id) {
    const el = $(id);
    if (!el) return;
    if (el.classList.contains("open")) {
      el.classList.remove("open");
    } else {
      el.classList.add("open");
      focusFloatWin(el);
      if (id === "win-dvr") renderDvrWindow();
      if (id === "win-notes") renderNotesWindow();
      if (id === "win-ambient") renderAmbientWindow();
    }
    syncDockActiveStates();
  }

  function focusFloatWin(el) {
    document.querySelectorAll(".float-win").forEach(w => w.classList.remove("focused"));
    state.zCounter += 1;
    el.style.zIndex = state.zCounter;
    el.classList.add("focused");
  }

  function syncDockActiveStates() {
    document.querySelectorAll("[data-toggle-win]").forEach(btn => {
      const target = $(btn.dataset.toggleWin);
      btn.classList.toggle("active", !!(target && target.classList.contains("open")));
    });
  }

  function initDraggableWindows() {
    document.querySelectorAll(".float-win").forEach(win => {
      win.addEventListener("mousedown", () => focusFloatWin(win));
      const bar = win.querySelector(".float-titlebar");
      if (!bar) return;
      let dragging = false, offsetX = 0, offsetY = 0;

      bar.addEventListener("mousedown", (e) => {
        if (e.target.closest("button")) return;
        dragging = true;
        focusFloatWin(win);
        const rect = win.getBoundingClientRect();
        offsetX = e.clientX - rect.left;
        offsetY = e.clientY - rect.top;
      });
      window.addEventListener("mousemove", (e) => {
        if (!dragging) return;
        const x = Math.max(8, Math.min(window.innerWidth - 120, e.clientX - offsetX));
        const y = Math.max(8, Math.min(window.innerHeight - 90, e.clientY - offsetY - 54));
        win.style.left = x + "px";
        win.style.top = y + "px";
        win.style.right = "auto";
        win.style.bottom = "auto";
      });
      window.addEventListener("mouseup", () => { dragging = false; });
    });
  }

  function renderDvrWindow() {
    const s = state.slots[state.activeSlot];
    const ch = getActiveChannel();
    $("dvrActiveInfo").innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
        <div>
          <div style="font-weight:700">${ch.name} (Ô ${state.activeSlot + 1})</div>
          <div style="font-size:11px;color:var(--text-400)">${s.recording ? `Đang ghi: ${formatSec(s.recSeconds)}` : "Sẵn sàng ghi hình cục bộ (.ts / .mp4)"}</div>
        </div>
        <button class="btn-primary" id="btnWinDvrToggle" style="${s.recording ? "background:#ef4444;color:#fff" : ""}">
          ${s.recording ? "■ Dừng & Lưu" : "● Bắt đầu ghi"}
        </button>
      </div>
    `;
    $("btnWinDvrToggle").onclick = () => toggleRecording(state.activeSlot);

    $("dvrWinList").innerHTML = state.recordings.slice(0, 4).map(r => `
      <div class="setting-row" style="padding:7px 0">
        <div>
          <div style="font-weight:600;font-size:12px">${r.title}</div>
          <div style="font-size:10.5px;color:var(--text-400)">${r.channel} • ${r.duration} • ${r.sizeMb} MB</div>
        </div>
      </div>
    `).join("");
  }

  function renderNotesWindow() {
    $("notesList").innerHTML = state.notes.map(n => `
      <div class="card-panel" style="padding:8px;margin-bottom:6px">
        <div style="font-size:10.5px;color:var(--accent);font-weight:700">${n.channel} • ${n.time}</div>
        <div style="font-size:12px;margin-top:2px">${n.text}</div>
      </div>
    `).join("");
    $("notesSnapCount").textContent = `${state.snapshots.length} ảnh PNG đã chụp`;
  }

  function renderAmbientWindow() {
    const now = new Date();
    const city = WEATHER_CITIES[state.settings.city] || WEATHER_CITIES.hcm;
    $("ambientClock").textContent = now.toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit", second: "2-digit" });
    $("ambientSolar").textContent = now.toLocaleDateString("vi-VN", { weekday: "long", day: "2-digit", month: "2-digit", year: "numeric" });
    // Simple Vietnamese Lunar info display for reference
    $("ambientLunar").textContent = "Âm lịch: 27 tháng 10 năm Bính Ngọ • Giờ Hoàng Đạo: Tý, Sửu, Mão, Ngọ";
    $("ambientWeather").innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center">
        <div>
          <div style="font-size:13px;font-weight:700">${city.name}</div>
          <div style="font-size:11.5px;color:var(--text-400)">${city.desc} • Cảm giác ${city.feels}°C</div>
        </div>
        <div style="font-size:26px;font-weight:800;color:var(--accent)">${city.temp}°C</div>
      </div>
      <div style="display:flex;gap:12px;margin-top:8px;font-size:11px;color:var(--text-400)">
        <span>💧 Độ ẩm: ${city.humidity}%</span>
        <span>💨 Gió: ${city.wind}</span>
        <span>🍃 AQI: ${city.aqi}</span>
      </div>
    `;
  }

  // Telemetry Real-time Chart
  function drawTelemetryChart() {
    const c = $("telemetryCanvas");
    if (!c || !$("win-telemetry").classList.contains("open")) return;
    const ctx = c.getContext("2d");
    const w = c.width, h = c.height;
    ctx.fillStyle = "#020617";
    ctx.fillRect(0, 0, w, h);

    ctx.strokeStyle = "rgba(148,163,184,0.12)";
    for (let i = 1; i < 4; i++) {
      ctx.beginPath();
      ctx.moveTo(0, (h / 4) * i);
      ctx.lineTo(w, (h / 4) * i);
      ctx.stroke();
    }

    const hist = state.telemetryHistory;
    ctx.beginPath();
    ctx.strokeStyle = "#22d3ee";
    ctx.lineWidth = 2;
    hist.forEach((v, idx) => {
      const x = (idx / (hist.length - 1)) * w;
      const y = h - Math.min(h - 8, (v / 14) * h);
      if (idx === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    });
    ctx.stroke();

    const ch = getActiveChannel();
    const s = ch.streams[state.slots[state.activeSlot].streamIdx] || ch.streams[0];
    $("kpiBitrate").textContent = hist[hist.length - 1].toFixed(1) + " Mbps";
    $("kpiPing").textContent = Math.max(12, Math.round(s.latency + (Math.random() * 10 - 5))) + " ms";
    $("kpiBuffer").textContent = (4.2 + Math.random() * 1.3).toFixed(1) + " s";
  }

  // ================= VIEW / DEVICE / LAYOUT SWITCHING =================
  function switchView(viewName) {
    state.view = viewName;
    document.querySelectorAll(".view-panel").forEach(p => p.classList.toggle("active", p.id === `view-${viewName}`));
    document.querySelectorAll(".rail-btn[data-view]").forEach(b => b.classList.toggle("active", b.dataset.view === viewName));
    if (viewName === "multiview") renderMultiViewStudio();
    if (viewName === "epg") renderEpgView();
    if (viewName === "vault") renderVaultView();
    if (viewName === "settings") renderLogs();
  }

  function setDevice(dev) {
    state.device = dev;
    document.body.dataset.device = dev;
    document.querySelectorAll("[data-device-btn]").forEach(b => b.classList.toggle("active", b.dataset.deviceBtn === dev));
    if (dev === "phone" && state.layout > 2) setLayout(1);
    if (dev === "tv") {
      toast("Chế độ Android TV 10-foot UI: dùng phím Mũi tên + Enter hoặc cửa sổ Remote ảo!", "ok");
    }
    renderChannelList();
  }

  function setLayout(n) {
    state.layout = n;
    if (state.activeSlot >= n) state.activeSlot = 0;
    document.querySelectorAll("[data-layout-btn]").forEach(b => b.classList.toggle("active", Number(b.dataset.layoutBtn) === n));
    renderVideoGrid();
  }

  // ================= REMOTE & KEYBOARD NAVIGATION =================
  function handleRemoteCommand(cmd) {
    const items = getFilteredChannels();
    if (cmd === "up" || cmd === "ch+") {
      state.tvFocusIndex = (state.tvFocusIndex - 1 + items.length) % items.length;
      if (cmd === "ch+") selectChannel(items[state.tvFocusIndex].id);
      renderChannelList();
    } else if (cmd === "down" || cmd === "ch-") {
      state.tvFocusIndex = (state.tvFocusIndex + 1) % items.length;
      if (cmd === "ch-") selectChannel(items[state.tvFocusIndex].id);
      renderChannelList();
    } else if (cmd === "ok") {
      if (items[state.tvFocusIndex]) selectChannel(items[state.tvFocusIndex].id);
    } else if (cmd === "left") {
      handleSlotAction(state.activeSlot, "back10");
    } else if (cmd === "right") {
      handleSlotAction(state.activeSlot, "nextsrc");
    } else if (cmd === "info") {
      state.showNerds = !state.showNerds;
      renderVideoGrid();
    } else if (cmd === "rec") {
      toggleRecording(state.activeSlot);
    } else if (cmd === "pip") {
      toggleFloatWin("win-pip");
    } else if (cmd === "multi") {
      setLayout(state.layout === 4 ? 1 : state.layout === 1 ? 2 : 4);
    }
  }

  // ================= ANIMATION & TIMERS =================
  function startMainLoops() {
    // 25 FPS canvas broadcast loop (smooth & low CPU)
    setInterval(() => {
      state.tick += 1;
      for (let i = 0; i < state.layout; i++) {
        const canvas = $(`slotCanvas_${i}`);
        if (canvas) {
          const ctx = canvas.getContext("2d");
          const s = state.slots[i];
          const ch = getChannel(s.channelId);
          drawBroadcastFrame(ctx, canvas.width, canvas.height, s, ch, state.tick, i !== state.activeSlot);
        }
      }
      // Floating PiP mirror
      if ($("win-pip").classList.contains("open")) {
        const pipC = $("pipCanvas");
        const s = state.slots[state.activeSlot];
        const ch = getActiveChannel();
        drawBroadcastFrame(pipC.getContext("2d"), pipC.width, pipC.height, s, ch, state.tick, false);
      }
    }, 40);

    // 1-second timer for DVR, Sleep Timer, Telemetry, Ambient Clock
    setInterval(() => {
      // DVR counters
      let anyRec = false;
      state.slots.forEach(s => {
        if (s.recording) {
          s.recSeconds += 1;
          anyRec = true;
        }
      });
      if (anyRec) {
        renderVideoGrid();
        if ($("win-dvr").classList.contains("open")) renderDvrWindow();
      }

      // Telemetry history
      const ch = getActiveChannel();
      const jitter = (Math.random() - 0.48) * 1.1;
      state.telemetryHistory.push(Math.max(1.2, ch.bitrate + jitter));
      if (state.telemetryHistory.length > 30) state.telemetryHistory.shift();
      drawTelemetryChart();

      // Update Nerds text if open
      const brEl = $(`nerdsBr_${state.activeSlot}`);
      if (brEl) brEl.textContent = state.telemetryHistory[state.telemetryHistory.length - 1].toFixed(1);

      // Ambient clock
      if ($("win-ambient").classList.contains("open")) renderAmbientWindow();

      // Sleep timer
      if (state.settings.sleepRemainingSec > 0) {
        state.settings.sleepRemainingSec -= 1;
        $("sleepBadge").style.display = "inline-flex";
        $("sleepBadge").textContent = `🌙 Tắt sau ${formatSec(state.settings.sleepRemainingSec)}`;
        if (state.settings.sleepRemainingSec === 0) {
          state.slots.forEach(s => { s.paused = true; });
          renderVideoGrid();
          toast("🌙 Hẹn giờ tắt đã kích hoạt — Đã tạm dừng toàn bộ luồng phát.", "warn");
          $("sleepBadge").style.display = "none";
        }
      }
    }, 1000);
  }

  // ================= EVENT WIRING =================
  function bindEvents() {
    // Device buttons
    document.querySelectorAll("[data-device-btn]").forEach(b => {
      b.onclick = () => setDevice(b.dataset.deviceBtn);
    });
    // Layout buttons
    document.querySelectorAll("[data-layout-btn]").forEach(b => {
      b.onclick = () => setLayout(Number(b.dataset.layoutBtn));
    });
    // Left rail view switching
    document.querySelectorAll(".rail-btn[data-view]").forEach(b => {
      b.onclick = () => switchView(b.dataset.view);
    });
    // Floating window toggles
    document.querySelectorAll("[data-toggle-win]").forEach(b => {
      b.onclick = () => toggleFloatWin(b.dataset.toggleWin);
    });
    document.querySelectorAll("[data-close-win]").forEach(b => {
      b.onclick = () => { $(b.dataset.closeWin).classList.remove("open"); syncDockActiveStates(); };
    });

    // Top bar quick actions
    $("btnQuickFailover").onclick = () => triggerFailover(state.activeSlot);
    $("btnQuickNerds").onclick = () => {
      state.showNerds = !state.showNerds;
      $("btnQuickNerds").classList.toggle("active", state.showNerds);
      renderVideoGrid();
    };
    $("btnQuickAudioOnly").onclick = () => {
      state.audioOnly = !state.audioOnly;
      $("audioBar").classList.toggle("open", state.audioOnly);
      $("btnQuickAudioOnly").classList.toggle("active", state.audioOnly);
      toast(state.audioOnly ? "🎧 Đã bật chế độ Nghe nền (Tiết kiệm 75% dữ liệu)" : "Đã tắt chế độ Nghe nền");
    };
    $("btnCloseAudioBar").onclick = () => {
      state.audioOnly = false;
      $("audioBar").classList.remove("open");
      $("btnQuickAudioOnly").classList.remove("active");
    };

    // Search & View toggle
    $("searchInput").oninput = (e) => { state.searchQuery = e.target.value; renderChannelList(); };
    $("btnListMode").onclick = () => {
      state.listMode = state.listMode === "list" ? "grid" : "list";
      $("btnListMode").textContent = state.listMode === "list" ? "⊞ Lưới" : "☰ Danh sách";
      renderChannelList();
    };

    // Quick swap channels in Multi-view
    $("btnSwapAudio").onclick = () => {
      state.activeSlot = (state.activeSlot + 1) % state.layout;
      renderVideoGrid();
      renderChannelList();
    };

    // Remote buttons
    document.querySelectorAll("[data-remote]").forEach(b => {
      b.onclick = () => handleRemoteCommand(b.dataset.remote);
    });

    // Speedtest simulation
    $("btnRunSpeedtest").onclick = () => {
      const el = $("speedtestResult");
      el.textContent = "Đang đo tốc độ CDN Việt Nam...";
      setTimeout(() => {
        const down = (82 + Math.random() * 65).toFixed(1);
        const ping = Math.round(14 + Math.random() * 18);
        el.textContent = `⬇ ${down} Mbps • Ping ${ping} ms • Đủ chuẩn xem 4 cửa sổ 4K60 cùng lúc`;
        addLog(`[Speedtest] Download ${down} Mbps, Ping ${ping} ms (Ổn định)`, "ok");
      }, 900);
    };

    // Add Note
    $("btnAddNote").onclick = () => {
      const text = $("noteInput").value.trim();
      if (!text) return;
      const ch = getActiveChannel();
      state.notes.unshift({ id: "n_" + Date.now(), channel: ch.name, time: new Date().toLocaleTimeString("vi-VN"), text });
      $("noteInput").value = "";
      renderNotesWindow();
      toast("📝 Đã lưu ghi chú kèm mốc thời gian!", "ok");
    };
    $("btnNoteSnap").onclick = () => takeSnapshot(state.activeSlot);

    // City weather selector
    $("citySelect").onchange = (e) => { state.settings.city = e.target.value; renderAmbientWindow(); };

    // Settings controls
    $("failFastRange").oninput = (e) => {
      state.settings.failFastSec = Number(e.target.value);
      $("failFastVal").textContent = state.settings.failFastSec + " giây";
    };
    $("hwDecodeToggle").onchange = (e) => {
      state.settings.hwDecode = e.target.checked;
      addLog(`[Media3] Chế độ giải mã: ${e.target.checked ? "Hardware (GPU)" : "Software (CPU)"}`, "ok");
    };
    $("sleepSelect").onchange = (e) => {
      const mins = Number(e.target.value);
      state.settings.sleepRemainingSec = mins * 60;
      if (mins === 0) $("sleepBadge").style.display = "none";
      toast(mins > 0 ? `🌙 Đã hẹn giờ tắt sau ${mins} phút` : "Đã tắt hẹn giờ ngủ");
    };
    document.querySelectorAll("[data-accent-pick]").forEach(btn => {
      btn.onclick = () => {
        document.body.dataset.accent = btn.dataset.accentPick;
        toast(`Đã đổi tông màu nhấn: ${btn.dataset.accentPick.toUpperCase()}`);
      };
    });

    // Add custom M3U8 channel
    $("btnAddCustomCh").onclick = () => {
      const name = $("customName").value.trim();
      const url = $("customUrl").value.trim();
      const group = $("customGroup").value.trim() || "Tùy chỉnh";
      const ref = $("customReferer").value.trim();
      if (!name || !url) {
        toast("Vui lòng nhập đủ Tên kênh và URL .m3u8 / YouTube!", "warn");
        return;
      }
      const newCh = {
        id: "custom_" + Date.now(),
        name,
        short: name.slice(0, 4).toUpperCase(),
        group,
        color: "#06b6d4",
        theme: "news",
        quality: "1080p",
        fps: 50,
        bitrate: 5.5,
        catchup: false,
        locked: false,
        epgNow: "Nguồn cá nhân vừa thêm",
        epgNext: "Phát liên tục 24/7",
        progress: 50,
        ticker: `${name.toUpperCase()} • CUSTOM STREAM ĐANG HOẠT ĐỘNG • HEADER: ${ref || "MẶC ĐỊNH"}`,
        streams: [{ type: url.includes("youtu") ? "youtube" : "hls", label: "Custom URL", url, latency: 38, headers: ref ? { Referer: ref } : {} }]
      };
      state.channels.unshift(newCh);
      $("customName").value = "";
      $("customUrl").value = "";
      $("customReferer").value = "";
      renderGroupChips();
      renderChannelList();
      selectChannel(newCh.id);
      switchView("live");
      addLog(`[Custom Source] Đã thêm kênh "${name}" (${url})`, "ok");
      toast(`✅ Đã thêm & phát ngay kênh: ${name}`, "ok");
    };

    // Export channels.json
    $("btnExportJson").onclick = () => {
      const payload = {
        updated_at: new Date().toISOString(),
        schema_version: "3.0",
        channels: state.channels.map(c => ({
          id: c.id, name: c.name, group: c.group, quality: c.quality,
          streams: c.streams.map(s => ({ type: s.type, url: s.url, headers: s.headers, latency_ms: s.latency }))
        }))
      };
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = "channels_export_v3.json";
      a.click();
      toast("⬇ Đã xuất file channels_export_v3.json!", "ok");
    };

    // Sync pipeline simulation
    $("btnSyncPipeline").onclick = () => {
      addLog("[Pipeline] Đang tải danh sách mới từ Cloudflare Pages CDN...", "warn");
      setTimeout(() => {
        addLog(`[Pipeline] Thành công! ${state.channels.length} kênh khả dụng, độ trễ TB 52ms.`, "ok");
        toast("🔄 Đã đồng bộ xong channels.json mới nhất!", "ok");
      }, 650);
    };

    // PIN Modal buttons
    $("btnPinCancel").onclick = () => $("pinModal").classList.remove("open");
    $("btnPinOk").onclick = () => {
      if ($("pinInput").value === state.settings.parentalPin) {
        state.settings.pinUnlocked = true;
        $("pinModal").classList.remove("open");
        toast("🔓 Đã mở khóa kênh bảo vệ!", "ok");
        if (pendingLockedChannelId) selectChannel(pendingLockedChannelId);
      } else {
        toast("❌ Sai mã PIN (mặc định: 1234)", "err");
      }
    };

    // Keyboard shortcuts
    window.addEventListener("keydown", (e) => {
      if (["INPUT", "TEXTAREA", "SELECT"].includes(document.activeElement.tagName)) return;
      if (e.key === "ArrowUp") { e.preventDefault(); handleRemoteCommand("up"); }
      if (e.key === "ArrowDown") { e.preventDefault(); handleRemoteCommand("down"); }
      if (e.key === "Enter") { handleRemoteCommand("ok"); }
      if (e.key.toLowerCase() === "p") toggleFloatWin("win-pip");
      if (e.key.toLowerCase() === "r") toggleFloatWin("win-remote");
      if (e.key.toLowerCase() === "i") handleRemoteCommand("info");
    });
  }

  // ================= BOOTSTRAP =================
  function init() {
    setDevice("desktop");
    renderGroupChips();
    renderChannelList();
    renderVideoGrid();
    renderLogs();
    renderAmbientWindow();
    initDraggableWindows();
    bindEvents();
    startMainLoops();
  }

  document.addEventListener("DOMContentLoaded", init);
})();
