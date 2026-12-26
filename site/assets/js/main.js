/* قِوام (QIWAM) — تفاعلات الموقع الثابت (بدون أي مكتبات خارجية) */
(function () {
  'use strict';

  var doc = document;
  var root = doc.documentElement;
  var reduceMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---------- Header scroll state ---------- */
  var header = doc.querySelector('[data-header]');
  if (header) {
    var ticking = false;
    var updateHeader = function () {
      header.classList.toggle('scrolled', window.scrollY > 24);
      ticking = false;
    };
    window.addEventListener('scroll', function () {
      if (!ticking) {
        window.requestAnimationFrame(updateHeader);
        ticking = true;
      }
    }, { passive: true });
    updateHeader();
  }

  /* ---------- Mobile navigation ---------- */
  var navToggle = doc.querySelector('[data-nav-toggle]');
  var mobileMenu = doc.getElementById('mobile-menu');
  if (navToggle && mobileMenu) {
    var setMenu = function (open) {
      navToggle.setAttribute('aria-expanded', String(open));
      mobileMenu.classList.toggle('open', open);
    };
    navToggle.addEventListener('click', function () {
      setMenu(navToggle.getAttribute('aria-expanded') !== 'true');
    });
    mobileMenu.addEventListener('click', function (event) {
      if (event.target.closest('a')) setMenu(false);
    });
    doc.addEventListener('keydown', function (event) {
      if (event.key === 'Escape' && mobileMenu.classList.contains('open')) {
        setMenu(false);
        navToggle.focus();
      }
    });
    window.addEventListener('resize', function () {
      if (window.innerWidth > 980) setMenu(false);
    });
  }

  /* ---------- Scroll spy (aria-current) ---------- */
  var spyLinks = Array.prototype.slice.call(doc.querySelectorAll('.nav-links a[href^="#"]'));
  var spySections = spyLinks.map(function (link) {
    return doc.getElementById(link.getAttribute('href').slice(1));
  }).filter(Boolean);
  if ('IntersectionObserver' in window && spySections.length) {
    var spyObserver = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        var id = '#' + entry.target.id;
        spyLinks.forEach(function (link) {
          if (link.getAttribute('href') === id) link.setAttribute('aria-current', 'true');
          else link.removeAttribute('aria-current');
        });
      });
    }, { rootMargin: '-38% 0px -55% 0px', threshold: 0 });
    spySections.forEach(function (section) { spyObserver.observe(section); });
  }

  /* ---------- Reveal on scroll ---------- */
  var revealEls = Array.prototype.slice.call(doc.querySelectorAll('[data-reveal]'));
  if (revealEls.length) {
    if (!('IntersectionObserver' in window) || reduceMotion) {
      revealEls.forEach(function (el) { el.classList.add('is-visible'); });
    } else {
      var revealObserver = new IntersectionObserver(function (entries, observer) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      }, { threshold: 0.12, rootMargin: '0px 0px -36px 0px' });
      revealEls.forEach(function (el) { revealObserver.observe(el); });
    }
  }

  /* ---------- Animated counters ---------- */
  var formatNumber = function (value) {
    return Math.round(value).toLocaleString('en-US');
  };
  var counters = Array.prototype.slice.call(doc.querySelectorAll('[data-count]'));
  if (counters.length) {
    var runCounter = function (el) {
      var target = parseInt(el.getAttribute('data-count'), 10);
      if (isNaN(target)) return;
      if (reduceMotion) {
        el.textContent = formatNumber(target);
        return;
      }
      var duration = 1700;
      var start = null;
      var step = function (now) {
        if (start === null) start = now;
        var progress = Math.min(1, (now - start) / duration);
        var eased = 1 - Math.pow(1 - progress, 3);
        el.textContent = formatNumber(target * eased);
        if (progress < 1) window.requestAnimationFrame(step);
        else el.textContent = formatNumber(target);
      };
      window.requestAnimationFrame(step);
    };
    if ('IntersectionObserver' in window && !reduceMotion) {
      var counterObserver = new IntersectionObserver(function (entries, observer) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) {
            runCounter(entry.target);
            observer.unobserve(entry.target);
          }
        });
      }, { threshold: 0.4 });
      counters.forEach(function (el) { counterObserver.observe(el); });
    }
  }

  /* ---------- Hero phone carousel ---------- */
  var phone = doc.querySelector('[data-phone]');
  if (phone) {
    var slides = Array.prototype.slice.call(phone.querySelectorAll('[data-slide]'));
    var dots = Array.prototype.slice.call(doc.querySelectorAll('[data-slide-dot]'));
    var slideIndex = 0;
    var slideTimer = null;
    var slidePaused = false;
    var showSlide = function (index) {
      if (!slides.length) return;
      slideIndex = (index + slides.length) % slides.length;
      slides.forEach(function (slide, i) {
        var active = i === slideIndex;
        slide.classList.toggle('is-active', active);
        slide.setAttribute('aria-hidden', String(!active));
      });
      dots.forEach(function (dot, i) {
        dot.setAttribute('aria-current', String(i === slideIndex));
      });
    };
    var stopSlides = function () {
      if (slideTimer) {
        window.clearInterval(slideTimer);
        slideTimer = null;
      }
    };
    var startSlides = function () {
      if (reduceMotion || slideTimer) return;
      slideTimer = window.setInterval(function () {
        if (!slidePaused && !doc.hidden) showSlide(slideIndex + 1);
      }, 4200);
    };
    dots.forEach(function (dot, i) {
      dot.addEventListener('click', function () { showSlide(i); });
    });
    var heroVisual = phone.closest('.hero-visual') || phone;
    heroVisual.addEventListener('mouseenter', function () { slidePaused = true; });
    heroVisual.addEventListener('mouseleave', function () { slidePaused = false; });
    heroVisual.addEventListener('focusin', function () { slidePaused = true; });
    heroVisual.addEventListener('focusout', function () { slidePaused = false; });
    doc.addEventListener('visibilitychange', function () {
      if (doc.hidden) stopSlides();
      else startSlides();
    });
    showSlide(0);
    startSlides();
  }

  /* ---------- Screenshots lightbox ---------- */
  var shotButtons = Array.prototype.slice.call(doc.querySelectorAll('.shot'));
  var lightbox = doc.getElementById('lightbox');
  if (shotButtons.length && lightbox) {
    var lbImg = doc.getElementById('lb-img');
    var lbCaption = doc.getElementById('lb-caption');
    var lbCount = doc.getElementById('lb-count');
    var lbClose = doc.getElementById('lb-close');
    var lbPrev = doc.getElementById('lb-prev');
    var lbNext = doc.getElementById('lb-next');
    var items = shotButtons.map(function (btn) {
      var img = btn.querySelector('img');
      return {
        full: btn.getAttribute('data-full'),
        caption: btn.getAttribute('data-caption') || '',
        alt: img ? img.getAttribute('alt') : '',
        num: btn.getAttribute('data-num') || ''
      };
    });
    var current = 0;
    var lastFocus = null;
    var renderShot = function (index) {
      current = (index + items.length) % items.length;
      var item = items[current];
      lbImg.src = item.full;
      lbImg.alt = item.alt;
      lbCaption.textContent = item.caption;
      lbCount.textContent = (item.num || String(current + 1).padStart(2, '0')) + ' / ' + items.length;
      [current + 1, current - 1].forEach(function (n) {
        var neighbor = items[(n + items.length) % items.length];
        if (neighbor && neighbor.full) {
          var preload = new Image();
          preload.src = neighbor.full;
        }
      });
    };
    var openLightbox = function (index) {
      lastFocus = doc.activeElement;
      renderShot(index);
      lightbox.hidden = false;
      root.classList.add('lb-open');
      lbClose.focus();
    };
    var closeLightbox = function () {
      lightbox.hidden = true;
      root.classList.remove('lb-open');
      lbImg.removeAttribute('src');
      if (lastFocus && typeof lastFocus.focus === 'function') lastFocus.focus();
    };
    shotButtons.forEach(function (btn, i) {
      btn.addEventListener('click', function () { openLightbox(i); });
    });
    lbPrev.addEventListener('click', function () { renderShot(current - 1); });
    lbNext.addEventListener('click', function () { renderShot(current + 1); });
    lbClose.addEventListener('click', closeLightbox);
    lightbox.addEventListener('click', function (event) {
      if (event.target.hasAttribute('data-lb-close')) closeLightbox();
    });
    doc.addEventListener('keydown', function (event) {
      if (lightbox.hidden) return;
      if (event.key === 'Escape') {
        event.preventDefault();
        closeLightbox();
      } else if (event.key === 'ArrowLeft') {
        /* RTL: التقدم نحو اليسار = اللقطة التالية */
        event.preventDefault();
        renderShot(current + 1);
      } else if (event.key === 'ArrowRight') {
        event.preventDefault();
        renderShot(current - 1);
      } else if (event.key === 'Home') {
        event.preventDefault();
        renderShot(0);
      } else if (event.key === 'End') {
        event.preventDefault();
        renderShot(items.length - 1);
      } else if (event.key === 'Tab') {
        var focusables = Array.prototype.slice.call(lightbox.querySelectorAll('button'));
        var first = focusables[0];
        var last = focusables[focusables.length - 1];
        if (event.shiftKey && doc.activeElement === first) {
          event.preventDefault();
          last.focus();
        } else if (!event.shiftKey && doc.activeElement === last) {
          event.preventDefault();
          first.focus();
        }
      }
    });
    var touchX = 0;
    var touchY = 0;
    lightbox.addEventListener('touchstart', function (event) {
      if (event.touches.length === 1) {
        touchX = event.touches[0].clientX;
        touchY = event.touches[0].clientY;
      }
    }, { passive: true });
    lightbox.addEventListener('touchend', function (event) {
      if (!event.changedTouches.length) return;
      var dx = event.changedTouches[0].clientX - touchX;
      var dy = event.changedTouches[0].clientY - touchY;
      if (Math.abs(dx) > 45 && Math.abs(dx) > Math.abs(dy)) {
        renderShot(current + (dx < 0 ? 1 : -1));
      }
    }, { passive: true });
  }

  /* ---------- Copy buttons (SHA-256 etc.) ---------- */
  var copyButtons = Array.prototype.slice.call(doc.querySelectorAll('[data-copy]'));
  copyButtons.forEach(function (btn) {
    btn.addEventListener('click', function () {
      var text = btn.getAttribute('data-copy') || '';
      var labelEl = btn.querySelector('[data-copy-label]') || btn;
      var original = labelEl.textContent;
      var done = function (ok) {
        labelEl.textContent = ok ? 'تم النسخ' : 'انسخ يدوياً';
        window.setTimeout(function () { labelEl.textContent = original; }, 2000);
      };
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text).then(function () { done(true); }, function () { fallbackCopy(); });
      } else {
        fallbackCopy();
      }
      function fallbackCopy() {
        var area = doc.createElement('textarea');
        area.value = text;
        area.setAttribute('readonly', '');
        area.style.position = 'fixed';
        area.style.opacity = '0';
        doc.body.appendChild(area);
        area.select();
        var ok = false;
        try { ok = doc.execCommand('copy'); } catch (err) { ok = false; }
        area.remove();
        done(ok);
      }
    });
  });
})();
