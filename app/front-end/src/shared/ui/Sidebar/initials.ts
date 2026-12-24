/** Chữ cái đầu của họ và tên, dùng làm ảnh đại diện: "Trần Minh Anh" thành "TA". */
export function initials(name: string) {
  const words = name.trim().split(/\s+/)
  const ends = words.length > 1 ? [words[0], words[words.length - 1]] : words
  return ends.map((word) => word.charAt(0).toLocaleUpperCase('vi')).join('')
}
