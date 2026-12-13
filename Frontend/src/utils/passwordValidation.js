export const STRONG_PASSWORD_REGEX =
  /^(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s])\S{8,100}$/;

export function getPasswordChecks(password = "") {
  return [
    {
      key: "length",
      label: "Từ 8 đến 100 ký tự",
      valid: password.length >= 8 && password.length <= 100,
    },
    {
      key: "uppercase",
      label: "Ít nhất 1 chữ viết hoa (A-Z)",
      valid: /[A-Z]/.test(password),
    },
    {
      key: "digit",
      label: "Ít nhất 1 chữ số (0-9)",
      valid: /\d/.test(password),
    },
    {
      key: "special",
      label: "Ít nhất 1 ký tự đặc biệt (@, #, !, $...)",
      valid: /[^A-Za-z0-9\s]/.test(password),
    },
  ];
}

export function validateStrongPassword(password = "") {
  if (/\s/.test(password)) {
    return "Mật khẩu không được chứa khoảng trắng.";
  }
  if (!STRONG_PASSWORD_REGEX.test(password)) {
    return "Mật khẩu phải từ 8 đến 100 ký tự, gồm ít nhất 1 chữ hoa, 1 chữ số và 1 ký tự đặc biệt.";
  }
  return "";
}
