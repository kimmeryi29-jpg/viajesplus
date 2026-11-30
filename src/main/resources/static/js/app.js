// Cotización en vivo (RN-01): misma regla que el servidor, tarifa × viajeros.
(function () {
  const form = document.getElementById('request-form');
  if (!form) return;
  const price = parseFloat(form.dataset.price);
  const input = form.querySelector('#viajeros');
  const total = document.getElementById('quote-total');
  const label = document.getElementById('quote-label');
  const max = parseInt(input.max || '20', 10);
  const money = (v) => '$' + Math.round(v).toLocaleString('es-CO').replace(/,/g, '.');

  function render() {
    const n = parseInt(input.value, 10);
    label.textContent = money(price) + ' × ' + (isNaN(n) ? 0 : n);
    total.textContent = !isNaN(n) && n >= 1 && n <= max ? money(price * n) : '—';
  }

  form.querySelectorAll('[data-step]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const n = (parseInt(input.value, 10) || 0) + parseInt(btn.dataset.step, 10);
      input.value = Math.min(Math.max(n, 1), max);
      render();
    });
  });
  input.addEventListener('input', render);
})();
