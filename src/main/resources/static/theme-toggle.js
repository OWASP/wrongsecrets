(function () {
  const toggle = document.getElementById('theme-toggle')

  function applyDarkMode (darkMode) {
    document.body.classList.toggle('dark-mode', darkMode)
    toggle.textContent = darkMode ? '🌙' : '☀️'
    toggle.setAttribute('aria-pressed', String(darkMode))
    localStorage.setItem('darkMode', darkMode ? 'true' : 'false')
    localStorage.setItem('darkmode-pref-set', 'true')
  }

  window.addEventListener('DOMContentLoaded', () => {
    applyDarkMode(localStorage.getItem('darkMode') === 'true')
  })

  toggle.addEventListener('click', () => {
    applyDarkMode(!document.body.classList.contains('dark-mode'))
  })
})()
