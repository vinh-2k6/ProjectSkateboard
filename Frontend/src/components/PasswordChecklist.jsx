import { getPasswordChecks } from "../utils/passwordValidation";

function PasswordChecklist({ password }) {
  const checks = getPasswordChecks(password);

  return (
    <ul className="mt-1.5 space-y-1 text-xs">
      {checks.map((item) => (
        <li
          key={item.key}
          className={item.valid ? "text-emerald-600 font-medium" : "text-gray-500"}
        >
          {item.valid ? "✓" : "•"} {item.label}
        </li>
      ))}
    </ul>
  );
}

export default PasswordChecklist;
