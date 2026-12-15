package com.aike.crm.service.impl;

import com.aike.crm.entity.Project;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.service.ProjectService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

@Service
public class ProjectServiceImpl extends ServiceImpl<ProjectMapper, Project> implements ProjectService {
}
