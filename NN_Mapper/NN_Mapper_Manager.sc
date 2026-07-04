NN_Mapper_Manager {
	var scroll_list, item_width, nnms, <moduleTensor, win;

	*new {
		arg moduleTensor;
		TypeAssert(moduleTensor,ModuleTensor,thisMethod);
		^super.new.init(moduleTensor);
	}

	visible_ {
		arg bool;
		win.visible_(bool);
	}

	init {
		arg moduleTensor_;
		nnms = List.new;
		moduleTensor = moduleTensor_;
		this.makeGui;
	}

	makeGui {
		win = Window("NN_Mapper Manager",Rect(0,0,400,400),false);
		win.view.decorator_(FlowLayout(win.bounds));

		item_width = win.view.decorator.bounds.width - (win.view.decorator.margin.x * 2);

		Button(win,Rect(0,0,item_width * 0.3,20))
		.states_([["New NN Mapper"]])
		.action_{
			arg but;
			fork({
				nnms.add(NN_Mapper(parent:this));
				this.reflow;
			},AppClock);
		};

		Button(win,Rect(0,0,item_width * 0.3,20))
		.states_([["Hide All"]])
		.action_{
			arg but;
			defer{
				nnms.do{arg nnm; nnm.win.visible_(false)};
				this.reflow;
			};
		};

		Button(win,Rect(0,0,item_width * 0.3,20))
		.states_([["Show All"]])
		.action_{
			arg but;
			defer{
				nnms.do{arg nnm; nnm.win.visible_(true)};
				this.reflow;
			};
		};

		win.view.decorator.nextLine;

		scroll_list = ScrollView(win,Rect(0,0,item_width,200));

		win.bounds_(win.view.decorator.used);

		win.front;
	}

	reflow {
		Task{
			var y = 0;
			scroll_list.removeAll;
			nnms.do{
				arg nnm, i;
				var cv = CompositeView(scroll_list,Rect(0,y,item_width,20));

				cv.background_(nnm.color);

				StaticText(cv,Rect(0,0,cv.bounds.width * 0.5,cv.bounds.height)).string_(nnm.name);

				Button(cv,Rect(cv.bounds.width * 0.5,0,cv.bounds.width * 0.25,cv.bounds.height))
				.states_([["Hidden",Color.gray,Color.white],["Shown",Color.white,Color.black]])
				.action_({
					arg but;
					nnm.win.visible_(but.value.asBoolean);
				})
				.value_(nnm.win.visible.asInteger);

				Button(cv,Rect(cv.bounds.width * 0.75,0,cv.bounds.width * 0.25,cv.bounds.height))
				.states_([["Free"]])
				.action_({
					arg but;
					nnms.removeAt(i);
					nnm.free;
					this.reflow;
				});

				y = y + cv.bounds.height;
			};
		}.play(AppClock);
	}

	save {
		^nnms.collect{arg nnm; nnm.save};
	}

	load {
		arg array;
		if(array.notNil){
			array.do{
				arg nnm_save;
				nnms.add(NN_Mapper(parent:this).load(nnm_save));
			};
			this.reflow;
		}
	}
}