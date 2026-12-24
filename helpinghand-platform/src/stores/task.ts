import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { HelpTask } from '../mock/tasks'
import { fetchTasks, createTask as createTaskApi, fetchMyTasks } from '../api/task'
import {
  acceptTask as acceptTaskApi,
  cancelOrderByTask,
  submitOrderByTask
} from '../api/order'

export interface PublishPayload {
  title: string
  category: string
  reward: number
  deadline: string
  location: string
  urgency: '普通' | '紧急'
  description: string
  tags: string[]
  /** 沟通语言标签（用户自由填写，选填） */
  langTags: string[]
}

function cloneTask(task: HelpTask): HelpTask {
  return { ...task, tags: [...task.tags], langTags: [...(task.langTags ?? [])] }
}

export const useTaskStore = defineStore('task', () => {
  const tasks = ref<HelpTask[]>([])
  const published = ref<HelpTask[]>([])
  const accepted = ref<HelpTask[]>([])
  const loading = ref(false)
  const loaded = ref(false)

  const myAccepted = computed(() => accepted.value)

  async function loadTasks(force = false) {
    if (loading.value) return
    if (loaded.value && !force) return
    loading.value = true
    try {
      const result = await fetchTasks({ page: 1, pageSize: 200 })
      tasks.value = result.list.map(cloneTask)
      loaded.value = true
    } finally {
      loading.value = false
    }
  }

  async function loadMyTasks() {
    const [publishedList, acceptedList] = await Promise.all([
      fetchMyTasks('published'),
      fetchMyTasks('accepted')
    ])
    published.value = publishedList.map(cloneTask)
    accepted.value = acceptedList.map(cloneTask)
  }

  async function acceptTask(id: string) {
    const task = tasks.value.find((item) => item.id === id)
    if (task && task.status !== '招募中') return false
    await acceptTaskApi(id)
    if (task) task.status = '进行中'
    await Promise.all([loadTasks(true), loadMyTasks()])
    return true
  }

  async function dropTask(id: string) {
    await cancelOrderByTask(id)
    const task = tasks.value.find((item) => item.id === id)
    if (task) task.status = '招募中'
    await Promise.all([loadTasks(true), loadMyTasks()])
  }

  async function completeTask(id: string) {
    await submitOrderByTask(id)
    const task = tasks.value.find((item) => item.id === id)
    if (task) task.status = '进行中'
    await Promise.all([loadTasks(true), loadMyTasks()])
  }

  async function publishTask(payload: PublishPayload) {
    const task = await createTaskApi(payload)
    tasks.value.unshift(cloneTask(task))
    published.value.unshift(cloneTask(task))
    return task
  }

  function findTask(id: string) {
    return tasks.value.find((task) => task.id === id)
  }

  return {
    tasks,
    published,
    accepted,
    loading,
    loaded,
    myAccepted,
    loadTasks,
    loadMyTasks,
    acceptTask,
    dropTask,
    completeTask,
    publishTask,
    findTask
  }
})
