(function (window) {
  'use strict';

  const KEYS = {
    bookings: 'smartshuttle_bookings',
    notifications: 'smartshuttle_notifications',
    profile: 'smartshuttle_profile',
    settings: 'smartshuttle_settings'
  };

  const LEGACY_KEYS = {
    bookings: 'smartshuttle.bookings.v1',
    profile: 'smartshuttle.profile.v1'
  };

  const USER_KEY = 'smartshuttle.user.v1';
  const SEARCH_SESSION_KEY = 'smartshuttle.search.v1';
  const NOTIFICATION_TYPES = ['success', 'warning', 'error', 'info'];
  const memoryStore = {};
  const migratedScopes = new Set();
  let storageAvailable = null;

  const DEFAULT_PROFILE = {
    name: 'Pengguna SmartShuttle',
    email: 'pengguna@smartshuttle.com',
    phone: '0812-3456-7890',
    tier: 'Member Terverifikasi',
    initials: 'PS'
  };

  const DEFAULT_SETTINGS = {
    notificationsEnabled: true,
    compactMode: false
  };

  function checkStorage() {
    if (storageAvailable !== null) {
      return storageAvailable;
    }

    try {
      const testKey = 'smartshuttle.storage.test';
      window.localStorage.setItem(testKey, '1');
      window.localStorage.removeItem(testKey);
      storageAvailable = true;
    } catch (error) {
      storageAvailable = false;
    }

    return storageAvailable;
  }

  function getAccountScope() {
    const user = getCurrentUser();
    if (!user || typeof user !== 'object') {
      return 'guest';
    }

    const identifier = user.id !== undefined && user.id !== null
      ? String(user.id).trim()
      : String(user.email || '').trim().toLowerCase();
    return identifier ? `account-${encodeURIComponent(identifier)}` : 'guest';
  }

  function getCurrentUser() {
    if (window.SmartShuttleAccount && typeof window.SmartShuttleAccount === 'object') {
      return window.SmartShuttleAccount;
    }
    return parseJSON(readRaw(USER_KEY, ''), null);
  }

  function getLegacyList(raw, propertyName) {
    const parsed = parseJSON(raw || '[]', []);
    const list = Array.isArray(parsed)
      ? parsed
      : (parsed && Array.isArray(parsed[propertyName]) ? parsed[propertyName] : []);
    return list;
  }

  function quarantineLegacyData(scope, type, items) {
    if (!items.length) {
      return;
    }

    const key = `smartshuttle.quarantine.v1.${scope}.${type}`;
    const stored = parseJSON(readRaw(key, '[]'), []);
    const existing = Array.isArray(stored) ? stored : [];
    writeRaw(key, JSON.stringify(existing.concat(items)));
  }

  function migrateLegacyDataForUser(user) {
    if (!user || !checkStorage()) {
      return;
    }

    const scope = getAccountScope();
    const migrationKey = `smartshuttle.account.v1.${scope}.migrated-v3`;
    if (migratedScopes.has(scope)) {
      return;
    }

    try {
      if (window.localStorage.getItem(migrationKey) === '1') {
        migratedScopes.add(scope);
        return;
      }

      const email = String(user.email || '').trim().toLowerCase();
      const oldProfile = parseJSON(
        window.localStorage.getItem(KEYS.profile) || window.localStorage.getItem(LEGACY_KEYS.profile) || '',
        null
      );
      const ownsLegacyProfile = Boolean(
        email && oldProfile && String(oldProfile.email || '').trim().toLowerCase() === email
      );
      const legacyBookings = [
        window.localStorage.getItem(KEYS.bookings),
        window.localStorage.getItem(LEGACY_KEYS.bookings)
      ].filter((value) => value !== null).flatMap((value) => getLegacyList(value, 'bookings'));
      const ownedBookings = legacyBookings.filter((booking) => {
        if (!booking || typeof booking !== 'object') {
          return false;
        }
        const ownerId = booking.userId || booking.accountId;
        if (ownerId !== undefined && ownerId !== null) {
          return String(ownerId) === String(user.id);
        }
        const ownerEmail = String(
          booking.userEmail || booking.accountEmail || booking.contactEmail || booking.email || ''
        ).trim().toLowerCase();
        return Boolean(email && ownerEmail === email);
      });
      const unrelatedBookings = legacyBookings.filter((booking) => !ownedBookings.includes(booking));
      quarantineLegacyData(scope, 'bookings', unrelatedBookings);
      const currentBookingKey = getAccountDataKey(KEYS.bookings);
      const currentBookings = getLegacyList(window.localStorage.getItem(currentBookingKey), 'bookings');
      if (ownedBookings.length) {
        const mergedBookings = currentBookings.slice();
        const seenBookingCodes = new Set(currentBookings.map((booking) =>
          String(booking && (booking.code || booking.id) || '').trim().toUpperCase()
        ).filter(Boolean));
        ownedBookings.forEach((booking) => {
          const code = String(booking.code || booking.id || '').trim().toUpperCase();
          if (!code || !seenBookingCodes.has(code)) {
            mergedBookings.push(booking);
            if (code) {
              seenBookingCodes.add(code);
            }
          }
        });
        window.localStorage.setItem(currentBookingKey, JSON.stringify(mergedBookings));
      }

      const existingBookings = getLegacyList(window.localStorage.getItem(currentBookingKey), 'bookings');
      const bookingCodes = new Set(ownedBookings.concat(existingBookings).map((booking) =>
        String(booking && (booking.code || booking.id) || '').trim().toUpperCase()
      ).filter(Boolean));
      const legacyNotifications = getLegacyList(
        window.localStorage.getItem(KEYS.notifications),
        'notifications'
      );
      const ownedNotifications = legacyNotifications.filter((item) => {
        const code = String(item && (item.code || '')).trim().toUpperCase();
        return code && bookingCodes.has(code);
      });
      quarantineLegacyData(
        scope,
        'notifications',
        legacyNotifications.filter((item) => !ownedNotifications.includes(item))
      );
      const currentNotificationsKey = getAccountDataKey(KEYS.notifications);
      const currentNotifications = getLegacyList(
        window.localStorage.getItem(currentNotificationsKey),
        'notifications'
      );
      if (ownedNotifications.length) {
        const mergedNotifications = currentNotifications.slice();
        const seenNotificationIds = new Set(currentNotifications.map((item) => String(item && item.id || '')));
        ownedNotifications.forEach((item) => {
          const id = String(item && item.id || '');
          if (!id || !seenNotificationIds.has(id)) {
            mergedNotifications.push(item);
            if (id) {
              seenNotificationIds.add(id);
            }
          }
        });
        window.localStorage.setItem(currentNotificationsKey, JSON.stringify(mergedNotifications));
      }

      const currentProfileKey = getAccountDataKey(KEYS.profile);
      if (ownsLegacyProfile && window.localStorage.getItem(currentProfileKey) === null) {
        window.localStorage.setItem(currentProfileKey, JSON.stringify(oldProfile));
      }

      window.localStorage.setItem(migrationKey, '1');
      migratedScopes.add(scope);
    } catch (error) {
      migratedScopes.delete(scope);
    }
  }

  function getAccountDataKey(key) {
    const dataKey = Object.keys(KEYS).find((name) => KEYS[name] === key);
    return dataKey ? `smartshuttle.account.v1.${getAccountScope()}.${dataKey}` : key;
  }

  function readRaw(key, fallback) {
    key = getAccountDataKey(key);
    if (Object.prototype.hasOwnProperty.call(memoryStore, key)) {
      return memoryStore[key];
    }
    if (!checkStorage()) {
      return fallback;
    }

    try {
      const raw = window.localStorage.getItem(key);
      return raw === null ? fallback : raw;
    } catch (error) {
      return fallback;
    }
  }

  function writeRaw(key, value) {
    key = getAccountDataKey(key);
    if (!checkStorage()) {
      memoryStore[key] = value;
      return false;
    }

    try {
      window.localStorage.setItem(key, value);
      delete memoryStore[key];
      return true;
    } catch (error) {
      memoryStore[key] = value;
      return false;
    }
  }

  function removeStoredKey(key) {
    key = getAccountDataKey(key);
    delete memoryStore[key];
    if (!checkStorage()) {
      return;
    }
    try {
      window.localStorage.removeItem(key);
    } catch (error) {
      delete memoryStore[key];
    }
  }

  function migrateLegacyData() {
    const user = getCurrentUser();
    if (!checkStorage() || getAccountScope() === 'guest') {
      return;
    }
    const scope = getAccountScope();
    if (user && scope !== 'guest') {
      migrateLegacyDataForUser(user);
    }
  }

  function emitChange(name) {
    if (!window.document || typeof window.CustomEvent !== 'function') {
      return;
    }
    window.document.dispatchEvent(new window.CustomEvent(`smartshuttle:${name}`));
  }

  function parseJSON(raw, fallback) {
    try {
      const parsed = JSON.parse(raw);
      return parsed === null || parsed === undefined ? fallback : parsed;
    } catch (error) {
      return fallback;
    }
  }

  function normalizeBooking(item) {
    if (!item || typeof item !== 'object') {
      return null;
    }
    const code = String(item.code || item.id || '').trim().toUpperCase();
    if (!code) {
      return null;
    }
    return Object.assign({}, item, {
      code,
      id: item.id || code
    });
  }

  function getBookings() {
    migrateLegacyData();
    const parsed = parseJSON(readRaw(KEYS.bookings, '[]'), []);
    const list = Array.isArray(parsed)
      ? parsed
      : (parsed && Array.isArray(parsed.bookings) ? parsed.bookings : []);
    const seen = new Set();

    return list
      .map(normalizeBooking)
      .filter((booking) => {
        if (!booking || seen.has(booking.code)) {
          return false;
        }
        seen.add(booking.code);
        return true;
      });
  }

  function reconcileAccountData(user) {
    if (!user || user.id === undefined || !user.email) {
      return;
    }

    migrateLegacyData();
    const expectedId = String(user.id);
    const expectedEmail = String(user.email).trim().toLowerCase();
    const bookings = getBookings();
    const ownedBookings = [];
    const unrelatedBookings = [];
    bookings.forEach((booking) => {
      const ownerId = booking.accountUserId || booking.userId || booking.accountId;
      const ownerEmail = String(
        booking.userEmail || booking.accountEmail || booking.contactEmail || booking.email || ''
      ).trim().toLowerCase();
      const isOwned = ownerId !== undefined && ownerId !== null
        ? String(ownerId) === expectedId
        : ownerEmail === expectedEmail;
      (isOwned ? ownedBookings : unrelatedBookings).push(booking);
    });

    if (unrelatedBookings.length) {
      const quarantineKey = `smartshuttle.quarantine.v1.${getAccountScope()}.bookings`;
      const prior = parseJSON(readRaw(quarantineKey, '[]'), []);
      writeRaw(quarantineKey, JSON.stringify(prior.concat(unrelatedBookings)));
      writeRaw(KEYS.bookings, JSON.stringify(ownedBookings));
    }

    const bookingCodes = new Set(ownedBookings.map((booking) => booking.code));
    const rawNotifications = parseJSON(readRaw(KEYS.notifications, '[]'), []);
    const notifications = (Array.isArray(rawNotifications)
      ? rawNotifications
      : (rawNotifications && Array.isArray(rawNotifications.notifications) ? rawNotifications.notifications : []))
      .map(normalizeNotification)
      .filter(Boolean);
    const ownedNotifications = notifications.filter((notification) =>
      notification.code && bookingCodes.has(notification.code)
    );
    if (ownedNotifications.length !== notifications.length) {
      const unrelatedNotifications = notifications.filter((notification) =>
        !notification.code || !bookingCodes.has(notification.code)
      );
      if (unrelatedNotifications.length) {
        const quarantineKey = `smartshuttle.quarantine.v1.${getAccountScope()}.notifications`;
        const prior = parseJSON(readRaw(quarantineKey, '[]'), []);
        writeRaw(quarantineKey, JSON.stringify(prior.concat(unrelatedNotifications)));
      }
      writeRaw(KEYS.notifications, JSON.stringify(ownedNotifications));
    }
  }

  function saveBooking(booking) {
    const normalized = normalizeBooking(booking);
    if (!normalized) {
      return false;
    }

    const bookings = getBookings().filter((item) => item.code !== normalized.code);
    bookings.unshift(normalized);
    const saved = writeRaw(KEYS.bookings, JSON.stringify(bookings));
    emitChange('bookingschange');
    return saved;
  }

  function findBooking(code) {
    const normalized = String(code || '').trim().toUpperCase();
    return getBookings().find((booking) => String(booking.code).toUpperCase() === normalized) || null;
  }

  function getBookingById(id) {
    return findBooking(id);
  }

  function updateBookingStatus(id, status) {
    const booking = findBooking(id);
    if (!booking || !status) {
      return null;
    }

    const updated = Object.assign({}, booking, {
      status: String(status),
      updatedAt: new Date().toISOString()
    });
    const bookings = getBookings().filter((item) => String(item.code).toUpperCase() !== String(updated.code).toUpperCase());
    bookings.unshift(updated);
    writeRaw(KEYS.bookings, JSON.stringify(bookings));
    emitChange('bookingschange');
    return updated;
  }

  function markPreviewCompleted(code) {
    const booking = findBooking(code);
    if (!booking) {
      return null;
    }
    if (booking.previewCompleted) {
      return booking;
    }

    const updated = Object.assign({}, booking, {
      previewCompleted: true,
      previewCompletedAt: new Date().toISOString()
    });
    const bookings = getBookings().filter((item) => item.code !== updated.code);
    bookings.unshift(updated);
    if (!writeRaw(KEYS.bookings, JSON.stringify(bookings))) {
      return null;
    }
    emitChange('bookingschange');
    return updated;
  }

  function getBookedSeats(scheduleId, travelDate) {
    const seats = new Set();
    getBookings()
      .filter((booking) => booking.scheduleId === scheduleId && booking.travelDate === travelDate)
      .forEach((booking) => {
        if (Array.isArray(booking.seats)) {
          booking.seats.forEach((seat) => seats.add(Number(seat)));
        }
      });
    return Array.from(seats);
  }

  function deriveInitials(name) {
    const initials = String(name || '')
      .trim()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
    return initials || DEFAULT_PROFILE.initials;
  }

  function getProfile() {
    migrateLegacyData();
    const dbUser = getCurrentUser();
    const base = dbUser && dbUser.name ? {
      name: dbUser.name,
      email: dbUser.email || DEFAULT_PROFILE.email,
      phone: dbUser.phone || DEFAULT_PROFILE.phone,
      tier: dbUser.role === 'admin' ? 'Administrator' : 'Member Terverifikasi',
      initials: deriveInitials(dbUser.name)
    } : DEFAULT_PROFILE;
    const parsed = parseJSON(readRaw(KEYS.profile, ''), null);
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
      return Object.assign({}, base);
    }

    const profile = Object.assign({}, base, parsed);
    profile.name = String(profile.name || base.name).trim() || base.name;
    profile.email = String(profile.email || base.email).trim() || base.email;
    profile.phone = String(profile.phone || base.phone).trim() || base.phone;
    profile.tier = base.tier;
    profile.initials = deriveInitials(profile.name);
    return profile;
  }

  function saveProfile(profile) {
    const current = getProfile();
    const next = profile && typeof profile === 'object' ? profile : {};
    const updated = Object.assign({}, current, {
      name: String(next.name === undefined ? current.name : next.name).trim() || current.name,
      email: String(next.email === undefined ? current.email : next.email).trim() || current.email,
      phone: String(next.phone === undefined ? current.phone : next.phone).trim() || current.phone,
      tier: 'Member Terverifikasi'
    });
    updated.initials = deriveInitials(updated.name);
    writeRaw(KEYS.profile, JSON.stringify(updated));
    emitChange('profilechange');
    return updated;
  }

  function getSettings() {
    migrateLegacyData();
    const parsed = parseJSON(readRaw(KEYS.settings, ''), null);
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
      return Object.assign({}, DEFAULT_SETTINGS);
    }

    return {
      notificationsEnabled: parsed.notificationsEnabled !== false,
      compactMode: parsed.compactMode === true
    };
  }

  function saveSettings(settings) {
    const current = getSettings();
    const next = settings && typeof settings === 'object' ? settings : {};
    const updated = {
      notificationsEnabled: next.notificationsEnabled === undefined
        ? current.notificationsEnabled
        : next.notificationsEnabled !== false,
      compactMode: next.compactMode === undefined
        ? current.compactMode
        : next.compactMode === true
    };
    writeRaw(KEYS.settings, JSON.stringify(updated));
    emitChange('settingschange');
    return updated;
  }

  function createNotificationId() {
    return `notif-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`;
  }

  function normalizeNotification(item) {
    if (!item || typeof item !== 'object') {
      return null;
    }

    const title = String(item.title || item.label || '').trim();
    const message = String(item.message || item.text || '').trim();
    if (!title && !message) {
      return null;
    }

    return {
      id: String(item.id || createNotificationId()),
      type: NOTIFICATION_TYPES.includes(item.type) ? item.type : 'info',
      title: title || 'Notifikasi SmartShuttle',
      message,
      eventKey: String(item.eventKey || ''),
      code: String(item.code || '').trim().toUpperCase(),
      createdAt: item.createdAt || new Date().toISOString(),
      read: Boolean(item.read)
    };
  }

  function getNotifications() {
    migrateLegacyData();
    const parsed = parseJSON(readRaw(KEYS.notifications, '[]'), []);
    const list = Array.isArray(parsed)
      ? parsed
      : (parsed && Array.isArray(parsed.notifications) ? parsed.notifications : []);
    const bookingCodes = new Set(getBookings().map((booking) => booking.code));
    return list
      .map(normalizeNotification)
      .filter(Boolean)
      .filter((notification) => !notification.code || bookingCodes.has(notification.code))
      .sort((first, second) => new Date(second.createdAt) - new Date(first.createdAt));
  }

  function addNotification(notification) {
    const normalized = normalizeNotification(notification);
    if (!normalized) {
      return null;
    }

    const notifications = getNotifications();
    if (normalized.eventKey && notifications.some((item) => item.eventKey === normalized.eventKey)) {
      return null;
    }

    notifications.unshift(normalized);
    writeRaw(KEYS.notifications, JSON.stringify(notifications.slice(0, 60)));
    emitChange('notificationschange');
    return normalized;
  }

  function markNotificationRead(id) {
    let updated = null;
    const notifications = getNotifications().map((item) => {
      if (item.id !== id) {
        return item;
      }
      updated = Object.assign({}, item, { read: true });
      return updated;
    });

    if (!updated) {
      return null;
    }

    writeRaw(KEYS.notifications, JSON.stringify(notifications));
    emitChange('notificationschange');
    return updated;
  }

  function markAllNotificationsRead() {
    let changed = 0;
    const notifications = getNotifications().map((item) => {
      if (item.read) {
        return item;
      }
      changed += 1;
      return Object.assign({}, item, { read: true });
    });

    if (changed > 0) {
      writeRaw(KEYS.notifications, JSON.stringify(notifications));
      emitChange('notificationschange');
    }
    return changed;
  }

  function deleteNotification(id) {
    const notifications = getNotifications();
    const filtered = notifications.filter((item) => item.id !== id);
    if (filtered.length === notifications.length) {
      return false;
    }

    writeRaw(KEYS.notifications, JSON.stringify(filtered));
    emitChange('notificationschange');
    return true;
  }

  function getUnreadNotificationCount() {
    return getNotifications().filter((item) => !item.read).length;
  }

  function getStats() {
    const bookings = getBookings();
    return bookings.reduce((stats, booking) => {
      stats.trips += 1;
      stats.seats += Number(booking.passengers) || (Array.isArray(booking.seats) ? booking.seats.length : 0);
      return stats;
    }, { trips: 0, seats: 0 });
  }

  function resetDemoData() {
    migrateLegacyData();
    Object.keys(KEYS).forEach((key) => removeStoredKey(KEYS[key]));
    const scope = getAccountScope();
    if (scope !== 'guest' && checkStorage()) {
      try {
        window.localStorage.setItem(`smartshuttle.account.v1.${scope}.migrated-v3`, '1');
        migratedScopes.add(scope);
      } catch (error) {
        migratedScopes.delete(scope);
      }
    }

    try {
      window.sessionStorage.removeItem(SEARCH_SESSION_KEY);
    } catch (error) {
      delete memoryStore[SEARCH_SESSION_KEY];
    }

    emitChange('bookingschange');
    emitChange('notificationschange');
    emitChange('profilechange');
    emitChange('settingschange');
    return true;
  }

  window.SmartShuttleStorage = {
    KEYS,
    DEFAULT_SETTINGS,
    isAvailable: checkStorage,
    getBookings,
    reconcileAccountData,
    saveBooking,
    findBooking,
    getBookingById,
    updateBookingStatus,
    markPreviewCompleted,
    getBookedSeats,
    getProfile,
    saveProfile,
    getSettings,
    saveSettings,
    getNotifications,
    addNotification,
    markNotificationRead,
    markAllNotificationsRead,
    deleteNotification,
    getUnreadNotificationCount,
    getStats,
    resetDemoData
  };
})(window);
