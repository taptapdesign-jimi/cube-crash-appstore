(() => {
  const page = document.documentElement;
  const motion = window.matchMedia("(any-pointer: fine) and (prefers-reduced-motion: no-preference)");
  let frame = 0;
  let x = 0;
  let y = 0;

  function paint() {
    frame = 0;
    page.style.setProperty("--orbit-x", x.toFixed(3));
    page.style.setProperty("--orbit-y", y.toFixed(3));
  }

  function move(event) {
    if (!motion.matches || event.pointerType !== "mouse") return;
    x = Math.max(-1, Math.min(1, event.clientX * 2 / window.innerWidth - 1));
    y = Math.max(-1, Math.min(1, event.clientY * 2 / window.innerHeight - 1));
    if (!frame) frame = requestAnimationFrame(paint);
  }

  function reset() {
    if (frame) cancelAnimationFrame(frame);
    x = 0;
    y = 0;
    paint();
  }

  window.addEventListener("pointermove", move, { passive: true });
  page.addEventListener("pointerleave", reset);
  window.addEventListener("blur", reset);
  motion.addEventListener("change", reset);
})();
