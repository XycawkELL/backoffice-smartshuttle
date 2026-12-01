(function (window) {
  'use strict';

  const Data = window.SmartShuttleData;
  const Storage = window.SmartShuttleStorage;
  const Notifications = window.SmartShuttleNotifications;
  const TrackingData = window.SmartShuttleTrackingData;
  const ROUTE_PREVIEW_DURATION_MS = 45000;
  const SAMPLE_DRIVERS = [
    'Budi Santoso',
    'Agus Setiawan',
    'Dedi Kurniawan',
    'Rizky Pratama',
    'Andi Wijaya',
    'Hendra Saputra',
    'Fajar Nugraha',
    'Eko Prabowo'
  ];
  const PLATE_REGIONS = ['B', 'D', 'E', 'F', 'H', 'K', 'L', 'AB'];

  const state = {
    initialized: false,
    activeTrip: null,
    routeMap: null,
    lookupTimer: null,
    lookupToken: 0,
    mapMode: 'none',
    map: null,
    mapRouteLine: null,
    mapTraveledLine: null,
    mapBusMarker: null,
    mapStatusSet: false,
    fallbackBus: null,
    fallbackTraveled: null,
    fallbackProject: null,
    previewProgress: 0,
    previewRunning: false,
    previewSpeedMultiplier: 1,
    previewFrame: null,
    previewLastFrame: 0
  };

  const elements = {};

  function get(id) {
    return document.getElementById(id);
  }

  function escape(value) {
    return Notifications.escapeHTML(value);
  }

  function setError(message) {
    if (elements.code) {
      elements.code.classList.toggle('is-invalid', Boolean(message));
      if (message) {
        elements.code.setAttribute('aria-invalid', 'true');
      } else {
        elements.code.removeAttribute('aria-invalid');
      }
    }
    if (!elements.error) {
      return;
    }
    elements.error.textContent = message || '';
    elements.error.hidden = !message;
  }

  function setLookupLoading(isLoading) {
    if (!elements.submit) {
      return;
    }
    elements.submit.disabled = isLoading;
    elements.submit.classList.toggle('is-loading', isLoading);
    elements.submit.setAttribute('aria-busy', isLoading ? 'true' : 'false');
    const label = elements.submit.querySelector('.btn__label');
    if (label) {
      label.textContent = isLoading ? 'Mencari tiket...' : 'Lacak Bus';
    }
  }

  function setMapStatus(message) {
    if (elements.mapStatus) {
      elements.mapStatus.textContent = message;
    }
  }

  function normalizeStoredBooking(booking) {
    const route = Data.getRoute(booking.originId, booking.destinationId) || Data.getRouteById(booking.routeId);
    const schedule = Data.getSchedule(booking.scheduleId);

    if (!route) {
      return null;
    }

    const bookingDriver = booking.driverName || (schedule && schedule.driverName);
    const bookingPlate = booking.plate || (schedule && schedule.plate);
    const sampleVehicle = getSampleVehicleDetails(booking.code);
    return {
      code: booking.code,
      route,
      schedule: schedule || {
        departure: booking.departure,
        arrival: booking.arrival,
        arrivalDayOffset: booking.arrivalDayOffset || 0,
        durationMinutes: booking.durationMinutes,
        busName: booking.busName,
        busClass: booking.busClass,
        plate: booking.plate,
        driverName: booking.driverName,
        operatorName: booking.operatorName || booking.busName
      },
      travelDate: booking.travelDate,
      busName: booking.busName,
      busClass: booking.busClass,
      plate: bookingPlate || sampleVehicle.plate,
      driverName: bookingDriver || sampleVehicle.driverName,
      status: booking.status,
      previewCompleted: Boolean(booking.previewCompleted),
      operatorName: booking.operatorName || (schedule && schedule.operatorName) || booking.busName,
      note: 'Tiket yang tersimpan di browser ini',
      sourceLabel: bookingDriver && bookingPlate
        ? 'Tiket tersimpan'
        : 'Tiket tersimpan · identitas contoh'
    };
  }

  function getSampleVehicleDetails(code) {
    let seed = 2166136261;
    const value = String(code || '');
    for (let index = 0; index < value.length; index += 1) {
      seed ^= value.charCodeAt(index);
      seed = Math.imul(seed, 16777619);
    }

    function nextRandom() {
      seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
      return seed / 4294967296;
    }

    const driverName = SAMPLE_DRIVERS[Math.floor(nextRandom() * SAMPLE_DRIVERS.length)];
    const region = PLATE_REGIONS[Math.floor(nextRandom() * PLATE_REGIONS.length)];
    const number = 1000 + Math.floor(nextRandom() * 9000);
    const letters = 'ABCDEFGHJKLMNPRSTUVWXYZ';
    const suffix = Array.from({ length: 3 }, () => letters[Math.floor(nextRandom() * letters.length)]).join('');
    return { driverName, plate: `${region} ${number} ${suffix}` };
  }

  function clearMap() {
    if (state.previewFrame !== null) {
      window.cancelAnimationFrame(state.previewFrame);
      state.previewFrame = null;
    }

    if (state.map) {
      try {
        state.map.off();
        state.map.remove();
      } catch (error) {
        state.map = null;
      }
    }

    state.map = null;
    state.mapRouteLine = null;
    state.mapTraveledLine = null;
    state.mapBusMarker = null;
    state.fallbackBus = null;
    state.fallbackTraveled = null;
    state.fallbackProject = null;
    state.mapStatusSet = false;
    state.mapMode = 'none';

    if (elements.map) {
      elements.map.innerHTML = '';
      elements.map.hidden = false;
    }
    if (elements.mapFallback) {
      elements.mapFallback.innerHTML = '';
      elements.mapFallback.hidden = true;
    }
  }

  function buildSvgPath(points, project) {
    return points.map((point, index) => {
      const projected = project(point);
      return `${index === 0 ? 'M' : 'L'}${projected.x.toFixed(1)} ${projected.y.toFixed(1)}`;
    }).join(' ');
  }

  function updateRoutePreviewMap() {
    if (!state.routeMap) {
      return;
    }

    const point = TrackingData.pointAtProgress(state.routeMap, state.previewProgress);
    if (!point) {
      return;
    }

    if (state.map && state.mapBusMarker) {
      state.mapBusMarker.setLatLng([point.lat, point.lng]);
      if (state.mapTraveledLine) {
        state.mapTraveledLine.setLatLngs(TrackingData.sliceAtProgress(state.routeMap, state.previewProgress));
      }
      return;
    }

    if (state.fallbackBus && state.fallbackProject) {
      const projected = state.fallbackProject([point.lat, point.lng]);
      state.fallbackBus.setAttribute(
        'transform',
        `translate(${projected.x.toFixed(1)} ${projected.y.toFixed(1)})`
      );
      if (state.fallbackTraveled) {
        state.fallbackTraveled.setAttribute('d', buildSvgPath(
          TrackingData.sliceAtProgress(state.routeMap, state.previewProgress),
          state.fallbackProject
        ));
      }
    }
  }

  function updateRoutePreviewControls() {
    const previewComplete = state.previewProgress >= 100;
    if (elements.previewToggle) {
      const label = elements.previewToggle.querySelector('.btn__label');
      const use = elements.previewToggle.querySelector('use');
      if (label) {
        label.textContent = state.previewRunning
          ? 'Jeda pratinjau'
          : (previewComplete ? 'Pratinjau selesai' : 'Jalankan pratinjau');
      }
      if (use) {
        use.setAttribute('href', state.previewRunning ? '#icon-pause' : '#icon-play');
      }
      elements.previewToggle.disabled = !state.routeMap || previewComplete;
      elements.previewToggle.setAttribute('aria-pressed', state.previewRunning ? 'true' : 'false');
    }
    if (elements.previewReset) {
      elements.previewReset.disabled = !state.routeMap || state.previewProgress === 0 || previewComplete;
    }
    if (elements.previewFill) {
      elements.previewFill.style.width = `${state.previewProgress}%`;
    }
    if (elements.previewProgress) {
      elements.previewProgress.textContent = `${Math.round(state.previewProgress)}% rute pratinjau`;
    }
    if (elements.previewTrack) {
      elements.previewTrack.setAttribute('aria-valuenow', String(Math.round(state.previewProgress)));
      elements.previewTrack.setAttribute('aria-valuetext', `${Math.round(state.previewProgress)} persen pratinjau rute`);
    }
    if ((state.map || state.mapMode === 'fallback') && state.previewRunning) {
      setMapStatus('Pratinjau rute · bukan GPS');
    } else if (state.routeMap) {
      setMapStatus('Rute rencana · OpenStreetMap');
    }
    if (elements.speedButtons) {
      elements.speedButtons.forEach((button) => {
        const active = Number(button.getAttribute('data-speed')) === state.previewSpeedMultiplier;
        button.classList.toggle('is-active', active);
        button.setAttribute('aria-pressed', active ? 'true' : 'false');
      });
    }
    if (elements.timeMode) {
      elements.timeMode.textContent = `Pratinjau rute dipercepat ${state.previewSpeedMultiplier}×. Bukan data GPS.`;
    }
    updatePreviewDetails();
  }

  function getPreviewStops() {
    if (!state.activeTrip) {
      return [];
    }
    const duration = Number(state.activeTrip.schedule.durationMinutes) ||
      Number(state.routeMap && state.routeMap.durationMinutes) ||
      Number(state.activeTrip.route.durationMinutes) || 0;
    const stops = state.routeMap && state.routeMap.stops.length
      ? state.routeMap.stops
      : Data.getTripStops(state.activeTrip.route, state.activeTrip.schedule);

    return stops.map((stop) => {
      const time = Data.addMinutesToTime(
        state.activeTrip.schedule.departure || '00:00',
        Math.round(duration * stop.offset)
      );
      return { name: stop.name, offset: stop.offset, time: time.time, dayOffset: time.dayOffset };
    });
  }

  function renderStops() {
    if (!elements.stops) {
      return;
    }
    elements.stops.innerHTML = getPreviewStops().map((stop) => `
      <li class="stop-item" data-offset="${stop.offset * 100}">
        <span class="stop-marker" aria-hidden="true"><span class="stop-marker__dot"></span></span>
        <div class="stop-copy">
          <div class="stop-heading">
            <span class="stop-name">${escape(stop.name)}</span>
            <span class="stop-time">${escape(stop.time)}${stop.dayOffset ? ' <small>+1 hari</small>' : ''}</span>
          </div>
          <span class="stop-status" data-stop-status>Menunggu pratinjau</span>
        </div>
      </li>
    `).join('');
    updatePreviewDetails();
  }

  function updatePreviewStops() {
    if (!elements.stops) {
      return;
    }
    let nextMarked = false;
    Array.from(elements.stops.querySelectorAll('.stop-item')).forEach((item, index, items) => {
      const offset = Number(item.getAttribute('data-offset'));
      const done = state.previewProgress >= 100 || state.previewProgress > offset;
      const next = !done && !nextMarked;
      const status = item.querySelector('[data-stop-status]');
      item.classList.toggle('stop-item--done', done);
      item.classList.toggle('stop-item--next', next);
      if (done) {
        if (status) status.textContent = 'Selesai';
      } else if (next) {
        if (status) {
          status.textContent = state.previewProgress === 0 && index === 0 ? 'Titik awal' : 'Berikutnya';
        }
        nextMarked = true;
      } else if (status) {
        status.textContent = 'Menunggu';
      }
      if (index === items.length - 1 && done && status) {
        status.textContent = 'Selesai · tujuan';
      }
    });
  }

  function updatePreviewDetails() {
    if (!state.activeTrip) {
      return;
    }
    const progress = Math.max(0, Math.min(100, state.previewProgress));
    const duration = Number(state.activeTrip.schedule.durationMinutes) ||
      Number(state.routeMap && state.routeMap.durationMinutes) ||
      Number(state.activeTrip.route.durationMinutes) || 0;
    const remaining = Math.ceil(duration * (1 - progress / 100));
    const arrival = Data.addMinutesToTime(Data.getNowTime(), remaining);
    const suffix = arrival.dayOffset > 0 ? (arrival.dayOffset === 1 ? ' besok' : ` +${arrival.dayOffset} hari`) : '';
    const status = progress >= 100
      ? 'Perjalanan selesai'
      : (state.previewRunning ? 'Dalam pratinjau' : (progress > 0 ? 'Pratinjau dijeda' : 'Siap dipratinjau'));
    const statusClass = progress >= 100 ? 'arrived' : (state.previewRunning ? 'transit' : 'scheduled');
    const stops = getPreviewStops();
    const nextStop = stops.find((stop) => progress < stop.offset * 100) || stops[stops.length - 1];
    const clock = progress >= 100 ? 'Selesai' : `${arrival.time}${suffix}`;
    const routeSpeed = Math.round(
      Number(state.activeTrip.route.distanceKm || (state.routeMap && state.routeMap.distanceKm) || 0) /
      Math.max(0.1, duration / 60)
    );
    const now = new Date();
    const updatedAt = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}:${String(now.getSeconds()).padStart(2, '0')}`;

    if (elements.statusBadge) {
      elements.statusBadge.className = `status-badge status-badge--${statusClass}`;
      elements.statusBadge.innerHTML = `<span class="status-dot" aria-hidden="true"></span>${status}`;
    }
    if (elements.eta) {
      elements.eta.textContent = progress >= 100 ? 'Selesai' : `± ${Data.formatDuration(remaining)}`;
    }
    if (elements.etaCaption) {
      elements.etaCaption.textContent = progress >= 100
        ? 'Pratinjau rute selesai; ini bukan konfirmasi kedatangan bus nyata.'
        : `Perkiraan tiba ${clock} berdasarkan progres pratinjau rute.`;
    }
    if (elements.etaHeader) elements.etaHeader.textContent = clock;
    if (elements.remainingHeader) elements.remainingHeader.textContent = progress >= 100 ? 'Selesai' : `± ${Data.formatDuration(remaining)}`;
    if (elements.updateHeader) elements.updateHeader.textContent = state.previewRunning ? updatedAt : (progress ? 'Dijeda' : 'Siap');
    if (elements.progressFill) elements.progressFill.style.width = `${progress}%`;
    if (elements.busMarker) elements.busMarker.style.left = `${Math.max(3, Math.min(97, progress))}%`;
    if (elements.progressBar) {
      elements.progressBar.setAttribute('aria-valuenow', String(Math.round(progress)));
      elements.progressBar.setAttribute('aria-valuetext', `${Math.round(progress)} persen pratinjau rute`);
    }
    if (elements.progressValue) elements.progressValue.textContent = `${Math.round(progress)}% pratinjau`;
    if (elements.progressContext) {
      elements.progressContext.textContent = progress >= 100
        ? `Perjalanan pratinjau selesai di ${state.activeTrip.route.destinationTerminal}.`
        : (progress === 0
          ? `Rute dari ${state.activeTrip.route.originTerminal} menuju ${state.activeTrip.route.destinationTerminal}.`
          : `Menuju ${nextStop ? nextStop.name : state.activeTrip.route.destinationName} · ${nextStop ? nextStop.time : clock}`);
    }
    if (elements.speed) {
      elements.speed.textContent = state.previewRunning
        ? `${routeSpeed * state.previewSpeedMultiplier} km/jam (pratinjau)`
        : (progress === 0 ? 'Siap (pratinjau)' : (progress >= 100 ? 'Selesai (pratinjau)' : 'Dijeda (pratinjau)'));
    }
    if (elements.lastUpdate) elements.lastUpdate.textContent = state.previewRunning ? updatedAt : (progress ? 'Dijeda' : 'Belum dimulai');
    updatePreviewStops();
  }

  function pauseRoutePreview() {
    state.previewRunning = false;
    state.previewLastFrame = 0;
    if (state.previewFrame !== null) {
      window.cancelAnimationFrame(state.previewFrame);
      state.previewFrame = null;
    }
    updateRoutePreviewControls();
  }

  function animateRoutePreview(timestamp) {
    if (!state.previewRunning) {
      return;
    }
    if (!state.previewLastFrame) {
      state.previewLastFrame = timestamp;
    }
    const elapsed = Math.min(100, Math.max(0, timestamp - state.previewLastFrame));
    state.previewLastFrame = timestamp;
    state.previewProgress = Math.min(
      100,
      state.previewProgress + ((elapsed * state.previewSpeedMultiplier) / ROUTE_PREVIEW_DURATION_MS) * 100
    );
    updateRoutePreviewMap();
    updateRoutePreviewControls();

    if (state.previewProgress >= 100) {
      const completedBooking = Storage.markPreviewCompleted(state.activeTrip.code);
      if (!completedBooking) {
        Notifications.error('Pratinjau selesai, tetapi statusnya tidak dapat disimpan pada tiket ini.');
      } else if (window.localStorage.getItem('smartshuttle.user.v1')) {
        fetch('api/bookings.php', {
          method: 'POST',
          credentials: 'same-origin',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            action: 'preview_completed',
            code: completedBooking.code
          })
        }).then(async (response) => {
          const result = await response.json();
          if (!response.ok || !result.success) {
            throw new Error(result.message || 'Status pratinjau belum tersimpan ke akun.');
          }
        }).catch((error) => {
          Notifications.error(error.message || 'Status pratinjau hanya tersimpan di browser ini.');
        });
      }
      pauseRoutePreview();
      return;
    }
    state.previewFrame = window.requestAnimationFrame(animateRoutePreview);
  }

  function toggleRoutePreview() {
    if (!state.routeMap || state.previewProgress >= 100) {
      return;
    }
    if (state.previewRunning) {
      pauseRoutePreview();
      return;
    }
    state.previewRunning = true;
    state.previewLastFrame = 0;
    updateRoutePreviewControls();
    state.previewFrame = window.requestAnimationFrame(animateRoutePreview);
  }

  function resetRoutePreview() {
    if (state.previewProgress >= 100) {
      return;
    }
    pauseRoutePreview();
    state.previewProgress = 0;
    updateRoutePreviewMap();
    updateRoutePreviewControls();
  }

  function setPreviewSpeed(value) {
    const speed = Number(value);
    if (![1, 2, 4].includes(speed)) {
      return;
    }
    state.previewSpeedMultiplier = speed;
    updateRoutePreviewControls();
  }

  function renderFallback(message) {
    state.mapMode = 'fallback';
    setMapStatus(message || 'Rute rencana · posisi GPS tidak tersedia');

    if (!elements.map || !elements.mapFallback) {
      return;
    }

    elements.map.hidden = true;
    elements.mapFallback.hidden = false;

    if (!state.routeMap) {
      elements.mapFallback.innerHTML = '<p class="map-fallback-empty">Peta rute belum tersedia.</p>';
      return;
    }

    const width = 640;
    const height = 320;
    const padding = 38;
    const project = TrackingData.createProjection(state.routeMap, width, height, padding);
    const start = project(state.routeMap.points[0]);
    const end = project(state.routeMap.points[state.routeMap.points.length - 1]);
    const startAnchor = start.x > width / 2 ? 'end' : 'start';
    const endAnchor = end.x > width / 2 ? 'end' : 'start';
    const startLabelX = start.x + (startAnchor === 'end' ? -8 : 8);
    const endLabelX = end.x + (endAnchor === 'end' ? -8 : 8);
    const basePath = buildSvgPath(state.routeMap.points, project);
    elements.mapFallback.innerHTML = `
      <svg viewBox="0 0 ${width} ${height}" preserveAspectRatio="xMidYMid meet" role="img" aria-label="Peta sederhana rute ${escape(state.routeMap.originName)} menuju ${escape(state.routeMap.destinationName)}">
        <path class="map-route-base" d="${basePath}"></path>
        <path class="map-route-traveled" d="${buildSvgPath(TrackingData.sliceAtProgress(state.routeMap, state.previewProgress), project)}" data-map-traveled></path>
        <circle class="map-stop map-stop--passed" cx="${start.x.toFixed(1)}" cy="${start.y.toFixed(1)}" r="4.5"></circle>
        <circle class="map-stop" cx="${end.x.toFixed(1)}" cy="${end.y.toFixed(1)}" r="4.5"></circle>
        <g data-map-bus transform="translate(${start.x.toFixed(1)} ${start.y.toFixed(1)})">
          <circle class="map-bus-marker__background" r="16"></circle>
          <svg class="map-bus-marker__icon" x="-10" y="-10" width="20" height="20" viewBox="0 0 24 24" aria-label="Penanda bus menuju ${escape(state.routeMap.destinationName)}"><use href="#icon-bus-front"></use></svg>
        </g>
        <text class="map-endpoint-label" x="${startLabelX.toFixed(1)}" y="${(start.y - 11).toFixed(1)}" text-anchor="${startAnchor}">${escape(state.routeMap.originName)}</text>
        <text class="map-endpoint-label" x="${endLabelX.toFixed(1)}" y="${(end.y - 11).toFixed(1)}" text-anchor="${endAnchor}">${escape(state.routeMap.destinationName)}</text>
      </svg>
    `;
    state.fallbackProject = project;
    state.fallbackBus = elements.mapFallback.querySelector('[data-map-bus]');
    state.fallbackTraveled = elements.mapFallback.querySelector('[data-map-traveled]');
    updateRoutePreviewMap();
    updateRoutePreviewControls();
  }

  function setupMap() {
    if (!elements.map || !elements.mapFallback) {
      return;
    }

    clearMap();
    state.mapMode = 'loading';
    setMapStatus('Menyiapkan peta...');

    if (!state.routeMap) {
      renderFallback('Peta rute tidak tersedia');
      return;
    }

    const L = window.L;
    if (!L || typeof L.map !== 'function') {
      renderFallback('Leaflet tidak tersedia · memakai peta sederhana');
      return;
    }

    try {
      state.mapMode = 'leaflet';
      state.map = L.map(elements.map, {
        zoomControl: true,
        attributionControl: true,
        scrollWheelZoom: false
      });

      const tiles = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 18,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a>'
      });

      tiles.once('tileerror', () => {
        if (!state.mapStatusSet) {
          state.mapStatusSet = true;
          setMapStatus('Sebagian peta gagal dimuat');
        }
      });
      tiles.addTo(state.map);

      state.mapRouteLine = L.polyline(state.routeMap.points, {
        color: '#C9D9EA',
        weight: 5,
        opacity: 0.95,
        lineCap: 'round',
        lineJoin: 'round'
      }).addTo(state.map);
      state.mapTraveledLine = L.polyline(TrackingData.sliceAtProgress(state.routeMap, state.previewProgress), {
        color: '#1264E8',
        weight: 5,
        opacity: 0.9,
        lineCap: 'round',
        lineJoin: 'round'
      }).addTo(state.map);

      const start = state.routeMap.points[0];
      const end = state.routeMap.points[state.routeMap.points.length - 1];

      L.circleMarker(start, {
        radius: 6,
        color: '#FFFFFF',
        weight: 2,
        fillColor: '#1264E8',
        fillOpacity: 1
      }).addTo(state.map).bindPopup(`<div class="map-popup"><strong>${escape(state.routeMap.originName)}</strong><span>Asal rute</span></div>`);

      const startPoint = TrackingData.pointAtProgress(state.routeMap, state.previewProgress);
      state.mapBusMarker = L.marker([startPoint.lat, startPoint.lng], {
        title: `Pratinjau bus menuju ${state.routeMap.destinationName}. Bukan posisi GPS aktual.`,
        keyboard: false,
        zIndexOffset: 800,
        icon: L.divIcon({
          className: 'bus-map-marker-wrap',
          html: '<span class="bus-map-marker"><svg class="icon" aria-hidden="true"><use href="#icon-bus-front"></use></svg></span>',
          iconSize: [36, 36],
          iconAnchor: [18, 18]
        })
      }).addTo(state.map).bindPopup(
        `<div class="map-popup"><strong>Pratinjau rute ke ${escape(state.routeMap.destinationName)}</strong><span>Animasi rute, bukan posisi GPS aktual.</span></div>`
      );

      L.circleMarker(end, {
        radius: 6,
        color: '#FFFFFF',
        weight: 2,
        fillColor: '#16A34A',
        fillOpacity: 1
      }).addTo(state.map).bindPopup(`<div class="map-popup"><strong>${escape(state.routeMap.destinationName)}</strong><span>Tujuan rute</span></div>`);

      state.map.fitBounds(state.mapRouteLine.getBounds(), { padding: [64, 64] });
      setMapStatus('Rute rencana · OpenStreetMap');
      updateRoutePreviewMap();
      updateRoutePreviewControls();

      window.setTimeout(() => {
        if (state.map) {
          state.map.invalidateSize();
        }
      }, 80);
    } catch (error) {
      clearMap();
      renderFallback('Peta interaktif tidak dapat dimuat · peta rute sederhana');
    }
  }

  function updateDynamicUI() {
    if (!state.activeTrip) {
      return;
    }
    updatePreviewDetails();
  }

  function renderTrip() {
    if (!state.activeTrip || !elements.dashboard) {
      return;
    }

    const trip = state.activeTrip;
    const route = trip.route;

    if (elements.routeTitle) {
      elements.routeTitle.textContent = `${route.originName} → ${route.destinationName}`;
    }
    if (elements.routeSubtitle) {
      elements.routeSubtitle.textContent = `${route.originTerminal} menuju ${route.destinationTerminal}`;
    }
    if (elements.busName) {
      elements.busName.textContent = `${trip.busName} · ${trip.busClass}`;
    }
    if (elements.startTerminal) {
      elements.startTerminal.textContent = route.originName;
    }
    if (elements.endTerminal) {
      elements.endTerminal.textContent = route.destinationName;
    }
    if (elements.trackCodeValue) {
      elements.trackCodeValue.textContent = trip.code;
    }
    if (elements.codeHeader) {
      elements.codeHeader.textContent = trip.code;
    }
    if (elements.operator) {
      elements.operator.textContent = trip.operatorName || trip.schedule.operatorName || 'Operator Resmi';
    }
    if (elements.departure) {
      elements.departure.textContent = trip.schedule.departure || '—';
    }
    if (elements.date) {
      elements.date.textContent = Data.formatDate(trip.travelDate);
    }
    if (elements.driver) {
      elements.driver.textContent = trip.driverName || 'Pengemudi Utama';
    }
    if (elements.plate) {
      elements.plate.textContent = trip.plate || '—';
    }
    if (elements.source) {
      elements.source.textContent = trip.sourceLabel;
    }

    renderStops();
    elements.empty.hidden = true;
    elements.dashboard.hidden = false;
    clearMap();
    setupMap();
    updateDynamicUI();
  }

  function performLookup(rawCode) {
    const code = String(rawCode || '').trim().toUpperCase();
    if (elements.code) {
      elements.code.value = code;
    }
    setError('');

    if (!code) {
      setError('Masukkan kode pemesanan terlebih dahulu.');
      if (elements.code) {
        elements.code.focus();
      }
      return;
    }

    if (!/^SS-(?:\d{4}-[A-Z0-9]{5}|[A-Z0-9]{4,8})$/.test(code)) {
      setError('Format kode tidak valid. Contoh yang benar: SS-2026-AB12C.');
      Notifications.error('Kode pemesanan belum sesuai format.');
      if (elements.code) {
        elements.code.focus();
      }
      return;
    }

    state.lookupToken += 1;
    const token = state.lookupToken;
    pauseRoutePreview();
    state.previewProgress = 0;
    updateRoutePreviewControls();
    if (state.lookupTimer) {
      window.clearTimeout(state.lookupTimer);
    }
    setLookupLoading(true);

    state.lookupTimer = window.setTimeout(() => {
      if (token !== state.lookupToken) {
        return;
      }

      const booking = Storage.findBooking(code);
      if (booking && booking.paymentMethod === 'midtrans-installment' && booking.ticketIssued !== true) {
        setLookupLoading(false);
        state.activeTrip = null;
        state.routeMap = null;
        clearMap();
        updateRoutePreviewControls();
        setError('E-tiket belum diterbitkan. Selesaikan dan verifikasi pelunasan terlebih dahulu.');
        if (elements.empty) {
          elements.empty.hidden = false;
        }
        if (elements.dashboard) {
          elements.dashboard.hidden = true;
        }
        Notifications.warning('Pelacakan tersedia setelah pelunasan Midtrans terverifikasi.');
        return;
      }
      const trip = booking ? normalizeStoredBooking(booking) : null;

      setLookupLoading(false);

      if (!trip) {
        state.activeTrip = null;
        state.routeMap = null;
        clearMap();
        updateRoutePreviewControls();
        setError('Kode tiket tidak ditemukan pada perangkat ini. Gunakan kode dari tiket yang tersimpan di browser ini.');
        if (elements.empty) {
          elements.empty.hidden = false;
        }
        if (elements.dashboard) {
          elements.dashboard.hidden = true;
        }
        Notifications.error('Tiket dengan kode tersebut tidak ditemukan.');
        return;
      }

      state.activeTrip = trip;
      state.routeMap = TrackingData ? TrackingData.getRouteMap(trip.route.id) : null;
      state.previewProgress = trip.previewCompleted ? 100 : 0;
      state.previewSpeedMultiplier = 1;
      renderTrip();
      Notifications.success(`Tiket ${trip.code} ditemukan. Pratinjau rute siap dijalankan.`);
    }, 650);
  }

  function handleSubmit(event) {
    event.preventDefault();
    performLookup(elements.code ? elements.code.value : '');
  }

  function trackCode(code) {
    if (!state.initialized) {
      return;
    }
    if (elements.code) {
      elements.code.value = String(code || '').toUpperCase();
    }
    performLookup(code);
  }

  function invalidateMap() {
    if (state.map) {
      state.map.invalidateSize();
    }
  }

  function init() {
    if (state.initialized) {
      return;
    }

    elements.form = get('tracking-form');
    elements.code = get('tracking-code');
    elements.submit = get('tracking-submit');
    elements.error = get('tracking-error');
    elements.empty = get('tracking-empty');
    elements.dashboard = get('tracking-dashboard');
    elements.statusBadge = get('track-status-badge');
    elements.routeTitle = get('track-route-title');
    elements.routeSubtitle = get('track-route-subtitle');
    elements.busName = get('track-bus-name');
    elements.operator = get('track-operator');
    elements.codeHeader = get('track-code-header');
    elements.departure = get('track-departure');
    elements.eta = get('track-eta');
    elements.etaCaption = get('track-eta-caption');
    elements.etaHeader = get('track-eta-header');
    elements.remainingHeader = get('track-remaining-header');
    elements.updateHeader = get('track-update-header');
    elements.speed = get('track-speed');
    elements.lastUpdate = get('track-last-update');
    elements.trackCodeValue = get('track-code');
    elements.date = get('track-date');
    elements.driver = get('track-driver');
    elements.plate = get('track-plate');
    elements.source = get('track-source');
    elements.map = get('tracking-map');
    elements.mapFallback = get('tracking-map-fallback');
    elements.mapStatus = get('tracking-map-status');
    elements.previewToggle = get('route-preview-toggle');
    elements.previewReset = get('route-preview-reset');
    elements.previewTrack = get('track-progress');
    elements.previewFill = get('track-progress-fill');
    elements.previewProgress = get('track-progress-value');
    elements.progressBar = get('track-progress');
    elements.progressFill = get('track-progress-fill');
    elements.busMarker = get('track-bus-marker');
    elements.progressValue = get('track-progress-value');
    elements.progressContext = get('track-progress-context');
    elements.startTerminal = get('track-start-terminal');
    elements.endTerminal = get('track-end-terminal');
    elements.stops = get('track-stops');
    elements.timeMode = get('tracking-time-mode');
    elements.speedButtons = Array.from(document.querySelectorAll('#simulation-speed [data-speed]'));

    if (!elements.form || !elements.code || !elements.dashboard) {
      return;
    }

    elements.code.addEventListener('blur', () => {
      elements.code.value = elements.code.value.toUpperCase();
    });

    elements.code.addEventListener('input', () => {
      setError('');
    });

    elements.form.addEventListener('submit', handleSubmit);
    if (elements.previewToggle) {
      elements.previewToggle.addEventListener('click', toggleRoutePreview);
    }
    if (elements.previewReset) {
      elements.previewReset.addEventListener('click', resetRoutePreview);
    }
    elements.speedButtons.forEach((button) => {
      button.addEventListener('click', () => setPreviewSpeed(button.getAttribute('data-speed')));
    });

    document.addEventListener('smartshuttle:sectionchange', (event) => {
      if (!event.detail || event.detail.route === 'lacak') {
        window.setTimeout(invalidateMap, 80);
      } else {
        pauseRoutePreview();
      }
    });

    document.addEventListener('visibilitychange', () => {
      if (document.hidden) {
        pauseRoutePreview();
      }
    });

    window.addEventListener('resize', () => {
      window.requestAnimationFrame(invalidateMap);
    });

    window.addEventListener('beforeunload', () => {
      pauseRoutePreview();
      if (state.lookupTimer) {
        window.clearTimeout(state.lookupTimer);
      }
      if (state.map) {
        state.map.remove();
        state.map = null;
      }
    });

    state.initialized = true;
  }

  window.SmartShuttleTracking = {
    init,
    trackCode
  };
})(window);
