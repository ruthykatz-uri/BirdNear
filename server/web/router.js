// Which screen is shown. Each screen is a function (root, params) that may return a clean-up.
const screens = {};
const stack = [{ name: 'detect', params: {} }];
let cleanUp;
let onShow = () => {};

export function register(all, shown) {
  Object.assign(screens, all);
  onShow = shown;
}

export function show() {
  cleanUp?.();
  cleanUp = null;
  const { name, params } = stack.at(-1);
  const root = document.getElementById('screen');
  root.replaceChildren();
  root.className = name;
  window.scrollTo(0, 0);
  onShow(name, stack.length > 1, stack[0].name);
  cleanUp = screens[name](root, params);
}

/** Opens a screen on top of the current one. */
export function go(name, params = {}) {
  stack.push({ name, params });
  show();
}

export function back() {
  if (stack.length > 1) {
    stack.pop();
    show();
  }
}

export function tab(name) {
  stack.length = 0;
  stack.push({ name, params: {} });
  show();
}

export const replace = (name, params = {}) => {
  stack.pop();
  go(name, params);
};
