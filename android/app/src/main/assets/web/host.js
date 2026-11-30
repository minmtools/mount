function host(operation, data = '') {
  return window.prompt('mount:' + operation, data);
}
document.addEventListener('click', event => {
  const link = event.target.closest('a[href]');
  if (link && ['https:', 'http:'].includes(link.protocol)) {
    event.preventDefault();
    host('browse', link.href);
  }
});
