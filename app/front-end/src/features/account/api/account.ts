import { mockAccount } from '@/mocks/data'
import type { Account } from '../model/types'

// DỮ LIỆU MẪU: backend chưa có endpoint này.
export const getAccount = async (): Promise<Account> => mockAccount
