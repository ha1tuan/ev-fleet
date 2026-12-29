/** Bỏ dấu tiếng Việt để gõ "ba dinh" vẫn tìm được "Phường Ba Đình". */
function plain(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
}

/** Ô chọn phường lọc theo tên, không phân biệt dấu và chữ hoa. Chưa gõ gì thì hiện hết. */
export function wardMatches(name: string, search: string): boolean {
  const needle = plain(search.trim())
  if (!needle) return true
  return plain(name).includes(needle)
}
