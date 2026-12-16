(function () {
  window.TVApp = window.TVApp || {};

  // Broadcast live renderer for both multi-window slots and floating PiP
  function drawBroadcastFrame(ctx, w, h, slotState, channel, tick, isMuted) {
    if (!ctx || !channel) return;
    const t = tick * 0.03;

    // 1. Background by genre/theme
    const grad = ctx.createLinearGradient(0, 0, w, h);
    if (channel.theme === "sports") {
      grad.addColorStop(0, "#052e16");
      grad.addColorStop(0.55, "#14532d");
      grad.addColorStop(1, "#022c22");
    } else if (channel.theme === "news") {
      grad.addColorStop(0, "#0f172a");
      grad.addColorStop(0.5, "#1e1b4b");
      grad.addColorStop(1, "#090d1f");
    } else if (channel.theme === "finance") {
      grad.addColorStop(0, "#020617");
      grad.addColorStop(0.5, "#172554");
      grad.addColorStop(1, "#0f172a");
    } else if (channel.theme === "cinema") {
      grad.addColorStop(0, "#1e1033");
      grad.addColorStop(0.5, "#0f172a");
      grad.addColorStop(1, "#020617");
    } else if (channel.theme === "kids") {
      grad.addColorStop(0, "#0c4a6e");
      grad.addColorStop(0.5, "#0369a1");
      grad.addColorStop(1, "#1e1b4b");
    } else {
      grad.addColorStop(0, "#042f2e");
      grad.addColorStop(0.6, "#0f172a");
      grad.addColorStop(1, "#020617");
    }
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);

    // If slot is experiencing Failover / Network Drop
    if (slotState.failoverPhase) {
      ctx.fillStyle = "#020617";
      ctx.fillRect(0, 0, w, h);
      // Scanline static effect
      for (let i = 0; i < 42; i++) {
        const y = (i * 19 + tick * 7) % h;
        ctx.fillStyle = `rgba(148,163,184,${(Math.sin(tick + i) + 1) * 0.08})`;
        ctx.fillRect(0, y, w, 2);
      }
      ctx.fillStyle = "rgba(245, 158, 11, 0.9)";
      ctx.font = `700 ${Math.max(12, Math.floor(w * 0.026))}px Inter, sans-serif`;
      ctx.textAlign = "center";
      ctx.fillText("⚠ MẤT TÍN HIỆU — AUTO-FAILOVER ĐANG CHUYỂN NGUỒN...", w / 2, h / 2 - 6);
      ctx.fillStyle = "#94a3b8";
      ctx.font = `500 ${Math.max(10, Math.floor(w * 0.02))}px monospace`;
      ctx.fillText(slotState.failoverPhase, w / 2, h / 2 + 18);
      ctx.textAlign = "left";
      return;
    }

    // 2. Dynamic theme visuals
    ctx.save();
    if (channel.theme === "sports") {
      // Pitch markings
      ctx.strokeStyle = "rgba(255,255,255,0.16)";
      ctx.lineWidth = 2;
      ctx.strokeRect(w * 0.08, h * 0.18, w * 0.84, h * 0.64);
      ctx.beginPath();
      ctx.moveTo(w * 0.5, h * 0.18);
      ctx.lineTo(w * 0.5, h * 0.82);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(w * 0.5, h * 0.5, Math.min(w, h) * 0.14, 0, Math.PI * 2);
      ctx.stroke();

      // Animated ball & players
      const bx = w * (0.5 + Math.sin(t * 0.9) * 0.28);
      const by = h * (0.5 + Math.cos(t * 1.3) * 0.18);
      ctx.fillStyle = "#ffffff";
      ctx.beginPath();
      ctx.arc(bx, by, 5.5, 0, Math.PI * 2);
      ctx.fill();

      // Scorebug
      const sbW = Math.min(220, w * 0.45);
      ctx.fillStyle = "rgba(2,6,23,0.82)";
      ctx.fillRect(14, h * 0.18, sbW, 28);
      ctx.fillStyle = "#ef4444";
      ctx.fillRect(14, h * 0.18, 4, 28);
      ctx.fillStyle = "#f8fafc";
      ctx.font = "700 11px Inter, sans-serif";
      ctx.fillText("VIE  2 - 1  THA   •  74:18", 26, h * 0.18 + 18);
    } else if (channel.theme === "finance") {
      // Live candlestick/line market chart
      ctx.strokeStyle = "rgba(34,211,238,0.15)";
      for (let g = 1; g < 5; g++) {
        ctx.beginPath();
        ctx.moveTo(0, (h / 5) * g);
        ctx.lineTo(w, (h / 5) * g);
        ctx.stroke();
      }
      ctx.beginPath();
      ctx.strokeStyle = "#22d3ee";
      ctx.lineWidth = 2.4;
      for (let x = 0; x <= w; x += 14) {
        const y = h * 0.54 + Math.sin(x * 0.018 + t) * (h * 0.13) + Math.cos(x * 0.04 - t * 0.7) * 10;
        if (x === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.stroke();
    } else if (channel.theme === "cinema") {
      // Anamorphic spotlight orbs + letterbox bars
      for (let i = 0; i < 3; i++) {
        const cx = w * (0.25 + i * 0.25) + Math.sin(t * (0.6 + i * 0.2)) * 40;
        const cy = h * 0.48 + Math.cos(t * 0.8 + i) * 26;
        const r = Math.min(w, h) * 0.26;
        const rg = ctx.createRadialGradient(cx, cy, 4, cx, cy, r);
        rg.addColorStop(0, i === 1 ? "rgba(99,102,241,0.34)" : "rgba(34,211,238,0.22)");
        rg.addColorStop(1, "transparent");
        ctx.fillStyle = rg;
        ctx.beginPath();
        ctx.arc(cx, cy, r, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.fillStyle = "rgba(0,0,0,0.65)";
      ctx.fillRect(0, 0, w, h * 0.07);
      ctx.fillRect(0, h * 0.93, w, h * 0.07);
    } else {
      // News / Doc / Kids ambient broadcast globe & radar waves
      const cx = w * 0.5;
      const cy = h * 0.46;
      for (let i = 1; i <= 4; i++) {
        ctx.strokeStyle = `rgba(34, 211, 238, ${0.22 - i * 0.04})`;
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        ctx.arc(cx, cy, (Math.min(w, h) * 0.1 * i) + Math.sin(t + i) * 6, 0, Math.PI * 2);
        ctx.stroke();
      }
      // Rotating studio ring
      ctx.strokeStyle = "rgba(99, 102, 241, 0.45)";
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.arc(cx, cy, Math.min(w, h) * 0.22, t, t + Math.PI * 1.15);
      ctx.stroke();
    }

    // Center watermark + program title
    ctx.textAlign = "center";
    ctx.fillStyle = "rgba(248, 250, 252, 0.92)";
    ctx.font = `800 ${Math.max(15, Math.floor(w * 0.044))}px Inter, sans-serif`;
    ctx.fillText(channel.name, w / 2, h * 0.46);

    ctx.fillStyle = "rgba(148, 163, 184, 0.95)";
    ctx.font = `500 ${Math.max(10, Math.floor(w * 0.022))}px Inter, sans-serif`;
    ctx.fillText(channel.epgNow, w / 2, h * 0.46 + Math.max(18, h * 0.08));

    // Audio equalizer bars when not muted and not paused
    if (!isMuted && !slotState.paused) {
      const bars = 9;
      const startX = w / 2 - (bars * 7) / 2;
      const baseY = h * 0.46 + Math.max(36, h * 0.16);
      for (let b = 0; b < bars; b++) {
        const bh = 4 + Math.abs(Math.sin(t * 2.4 + b * 0.8)) * 16;
        ctx.fillStyle = b % 2 === 0 ? "#22d3ee" : "#818cf8";
        ctx.fillRect(startX + b * 7, baseY - bh, 4, bh);
      }
    }

    // Bottom Broadcast Ticker Bar (if enough height)
    if (h > 155) {
      const barH = 22;
      const barY = h - barH - 4;
      ctx.fillStyle = "rgba(2, 6, 23, 0.78)";
      ctx.fillRect(0, barY, w, barH);
      ctx.fillStyle = channel.color;
      ctx.fillRect(0, barY, 56, barH);
      ctx.textAlign = "left";
      ctx.fillStyle = "#fff";
      ctx.font = "800 10px Inter, sans-serif";
      ctx.fillText(slotState.timeshiftOffset < 0 ? `${slotState.timeshiftOffset}s` : "TRỰC TIẾP", 6, barY + 14);

      const text = channel.ticker + "   •   " + channel.ticker;
      const offset = (tick * 1.2) % (w + 480);
      ctx.save();
      ctx.beginPath();
      ctx.rect(60, barY, w - 64, barH);
      ctx.clip();
      ctx.fillStyle = "#e2e8f0";
      ctx.font = "500 10.5px Inter, sans-serif";
      ctx.fillText(text, w - offset, barY + 14.5);
      ctx.restore();
    }

    // Paused Badge
    if (slotState.paused) {
      ctx.fillStyle = "rgba(2, 6, 23, 0.55)";
      ctx.fillRect(0, 0, w, h);
      ctx.textAlign = "center";
      ctx.fillStyle = "#f8fafc";
      ctx.font = "800 18px Inter, sans-serif";
      ctx.fillText("⏸ TẠM DỪNG", w / 2, h / 2);
    }

    ctx.restore();
  }

  // Export current active slot canvas to real PNG download + DataURL for Snapshot Gallery
  function captureSnapshot(canvasEl, channel) {
    if (!canvasEl) return null;
    try {
      const dataUrl = canvasEl.toDataURL("image/png");
      return {
        id: "snap_" + Date.now(),
        channelName: channel.name,
        program: channel.epgNow,
        time: new Date().toLocaleTimeString("vi-VN"),
        dataUrl
      };
    } catch (e) {
      return null;
    }
  }

  window.TVApp.PLAYER = {
    drawBroadcastFrame,
    captureSnapshot
  };
})();
