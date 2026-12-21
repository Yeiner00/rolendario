// Calendario de demostración de la portada. Sin él, la página muestra el mes fijo del HTML.
(() => {
  const demo = document.querySelector('.demo');
  if (!demo) return;
  document.documentElement.classList.add('js');

  const es = document.documentElement.lang === 'es';
  const t = (a, b) => (es ? a : b);
  // Cada estado: clase de color, letra de la celda y nombre.
  const D = ['trabajo', 'D', t('Día', 'Day')];
  const N = ['noche', 'N', t('Noche', 'Night')];
  const M = ['trabajo', 'M', t('Mañana', 'Morning')];
  const T = ['tarde', t('T', 'A'), t('Tarde', 'Afternoon')];
  const W = ['trabajo', t('T', 'W'), t('Trabajo', 'Work')];
  const H = ['trabajo', '24', t('24 horas', '24 hours')];
  const L = ['libre', '', t('Libre', 'Off')];
  const roles = {
    '2d2n4l': [D, D, N, N, L, L, L, L],
    '24x48': [H, L, L],
    '8x8': [...Array(8).fill(W), ...Array(8).fill(L)],
    '6x6': [...Array(6).fill(W), ...Array(6).fill(L)],
    'mtn': [M, M, T, T, N, N, L, L, L],
  };

  const textos = {
    '2d2n4l': t('2 días, 2 noches y 4 libres', '2 day shifts, 2 nights, 4 days off'),
    '24x48': t('24 horas de trabajo y 48 de descanso', '24 hours on, 48 hours off'),
    '8x8': t('8 días de trabajo y 8 libres', '8 days on, 8 days off'),
    '6x6': t('6 días de trabajo y 6 libres', '6 days on, 6 days off'),
    'mtn': t('2 mañanas, 2 tardes, 2 noches y 3 libres', '2 mornings, 2 afternoons, 2 nights, 3 days off')
  };

  const celdas = [...demo.querySelectorAll('td')];
  const titulo = demo.querySelector('.mes p');
  const leyenda = demo.querySelector('.leyenda');
  const ciclo = demo.querySelector('.ciclo');
  // Días enteros en UTC para que el horario de verano no corra la cuenta.
  const ahora = new Date();
  const hoy = Date.UTC(ahora.getFullYear(), ahora.getMonth(), ahora.getDate()) / 864e5;
  let rol = roles['2d2n4l'];
  let posicion = 0;
  let mes = 0;

  const nombreMes = new Intl.DateTimeFormat(es ? 'es' : 'en-US', { month: 'long', timeZone: 'UTC' });

  function pintar() {
    const primero = new Date(Date.UTC(ahora.getFullYear(), ahora.getMonth() + mes, 1));
    const inicio = primero / 864e5 - primero.getUTCDay();
    const nombre = nombreMes.format(primero);
    titulo.textContent = `${nombre[0].toUpperCase()}${nombre.slice(1)} ${primero.getUTCFullYear()}`;
    celdas.forEach((celda, i) => {
      const dia = inicio + i;
      const fecha = new Date(dia * 864e5);
      const dentro = fecha.getUTCMonth() === primero.getUTCMonth();
      const n = rol.length;
      const [clase, letra, estado] = rol[(((dia - hoy + posicion) % n) + n) % n];
      // El color se extiende desde hoy, que es de donde sale el cálculo.
      const origen = mes === 0 ? hoy - inicio : 0;
      celda.style.setProperty('--espera', `${Math.abs(i - origen) * 14}ms`);
      celda.className = `e-${dentro ? clase : 'fuera'}`;
      celda.innerHTML = `<b>${fecha.getUTCDate()}</b>` + (dentro
        ? `<span class="oculto"> ${estado}</span>${letra && `<i aria-hidden="true">${letra}</i>`}` : '');
      if (dia === hoy) celda.setAttribute('aria-current', 'date');
      else celda.removeAttribute('aria-current');
    });
    leyenda.innerHTML = [...new Set(rol)].map(([c, , e]) => `<li class="e-${c}">${e}</li>`).join('');
  }

  function armarCiclo() {
    const detalle = demo.querySelector('.detalle');
    if (detalle) detalle.textContent = textos[marcado('rol')];
    // Los ciclos largos van en dos filas: una de trabajo y otra de días libres.
    ciclo.style.setProperty('--dias', rol.length > 9 ? rol.length / 2 : rol.length);
    ciclo.innerHTML = rol.map(([clase, letra, estado], i) =>
      `<label><input type="radio" name="hoy" value="${i}"${i === posicion ? ' checked' : ''} aria-label="${estado}, ${t('día', 'day')} ${i + 1} ${t('de', 'of')} ${rol.length}"><span class="e-${clase}">${letra || t('L', 'O')}</span></label>`).join('');
  }

  demo.addEventListener('change', ({ target }) => {
    if (target.name === 'rol') {
      rol = roles[target.value];
      posicion = 0;
      armarCiclo();
      pintar();
    } else if (target.name === 'hoy') {
      posicion = Number(target.value);
      mes = 0;
      pintar();
    } else if (target.name === 'tema') {
      celdas.forEach((celda) => celda.style.setProperty('--espera', '0ms'));
      demo.dataset.tema = target.value;
    }
  });
  demo.querySelector('.anterior').addEventListener('click', () => { mes -= 1; pintar(); });
  demo.querySelector('.siguiente').addEventListener('click', () => { mes += 1; pintar(); });

  // El navegador puede restaurar los botones elegidos al volver a la página.
  const marcado = (nombre) => demo.querySelector(`input[name="${nombre}"]:checked`).value;
  rol = roles[marcado('rol')];
  demo.dataset.tema = marcado('tema');
  armarCiclo();
  pintar();
})();
