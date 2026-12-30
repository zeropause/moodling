package com.moodling.app.goal

import kotlinx.coroutines.flow.Flow

class GoalRepository(
    private val dao: GoalDao,
) {
    suspend fun create(
        name: String,
        startDate: String,
        targetDate: String,
    ): GoalEntity {
        val validated = GoalValidator.validate(name, startDate, targetDate)
        val entity = GoalEntity(
            name = validated.name,
            startDate = validated.startDate.toString(),
            targetDate = validated.targetDate.toString(),
        )
        val id = dao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun update(
        id: Long,
        name: String,
        startDate: String,
        targetDate: String,
    ): GoalEntity {
        val validated = GoalValidator.validate(name, startDate, targetDate)
        val entity = GoalEntity(
            id = id,
            name = validated.name,
            startDate = validated.startDate.toString(),
            targetDate = validated.targetDate.toString(),
        )
        dao.update(entity)
        return entity
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun getById(id: Long): GoalEntity? = dao.getById(id)

    fun observeAll(): Flow<List<GoalEntity>> = dao.observeAll()
}
